// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.lsp

import com.intellij.javascript.nodejs.NodeModuleSearchUtil
import com.intellij.javascript.nodejs.util.NodePackage
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.text.SemVer
import java.io.IOException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readAttributes

internal const val PRISMA_PACKAGE_NAME: String = "prisma"

/** The scope of the Prisma packages that the CLI loads from the project, for example `@prisma/orm-postgres`. */
internal const val PRISMA_PACKAGE_SCOPE: String = "@prisma"
const val PRISMA_8_LSP_REGISTRY_KEY: String = "prisma.lsp.prisma8"

/** The only config file name that the Prisma 8 language server reads. */
internal const val PRISMA_8_CONFIG_NAME: String = "prisma.config.ts"
internal const val PRISMA_8_CONFIG_LOAD_FAILED_CODE: String = "PRISMA_CONFIG_LOAD_FAILED"

private const val CLI_ENTRY_PATH = "dist/prisma.js"

/**
 * The Prisma CLI that the project installs for a file.
 * Only the CLI of the project can serve a contract: the Prisma 8 language server executes `prisma.config.ts`,
 * and it refuses a project whose toolchain version differs from its own.
 */
sealed interface Prisma8Cli {
  /** [directory] holds `node_modules/prisma`, and [entry] is `dist/prisma.js` of the package. Only Prisma 8 and later have the entry. */
  data class Installed(val directory: VirtualFile, val entry: VirtualFile) : Prisma8Cli

  /** A `prisma` package without the entry is above the file. This is Prisma 7 or earlier, and it has no language server. */
  data object WithoutLanguageServer : Prisma8Cli

  /** No `prisma` package is above the file. */
  data object Missing : Prisma8Cli
}

/**
 * Returns `true` when the IDE uses the Prisma 8 language server for contracts.
 */
fun isPrisma8LspEnabled(): Boolean = Registry.`is`(PRISMA_8_LSP_REGISTRY_KEY, true)

/**
 * Finds the nearest `node_modules/prisma/dist/prisma.js` above [file], as the VS Code extension does.
 * A `prisma` package without the entry does not stop the search.
 */
fun findPrisma8Cli(project: Project, file: VirtualFile): Prisma8Cli {
  var result: Prisma8Cli = Prisma8Cli.Missing
  NodeModuleSearchUtil.processUpNodeModulesDirs(project, file) { nodeModules ->
    val packageDirectory = nodeModules.findChild(PRISMA_PACKAGE_NAME) ?: return@processUpNodeModulesDirs true
    val entry = packageDirectory.findFileByRelativePath(CLI_ENTRY_PATH)
    val directory = nodeModules.parent
    if (entry == null || entry.isDirectory || directory == null) {
      result = Prisma8Cli.WithoutLanguageServer
      return@processUpNodeModulesDirs true
    }
    result = Prisma8Cli.Installed(directory, entry)
    false
  }
  return result
}

/**
 * What tells the CLI at [entry] from the CLI that was there before: the version of the package, and the size and the modification time
 * of the entry. The version alone misses a package that is still incomplete, and the entry alone misses a package manager that gives
 * each file the same modification time. [size] and [modificationTime] are `null` when the disk has no entry.
 *
 * [scopedPackageVersions] holds the version of each `@prisma` package next to the CLI. The server process loads these packages
 * when it loads `prisma.config.ts`, so only a new process uses a new version of them.
 */
data class Prisma8CliIdentity(
  val entry: Path,
  val version: SemVer?,
  val size: Long?,
  val modificationTime: FileTime?,
  val scopedPackageVersions: Map<String, SemVer?> = emptyMap(),
)

/**
 * Reads the identity of the CLI at [entry], a `dist/prisma.js` file, from the disk.
 * The VFS can be behind the disk after an install, so the function does not use it. Call the function on a background thread.
 */
fun readPrisma8CliIdentity(entry: Path): Prisma8CliIdentity {
  val attributes = try {
    entry.readAttributes<BasicFileAttributes>().takeIf { it.isRegularFile }
  }
  catch (_: IOException) {
    null
  }
  if (attributes == null) return Prisma8CliIdentity(entry, null, null, null)
  // The entry is `dist/prisma.js` of the package directory.
  val packageDirectory = entry.parent?.parent
  val version = packageDirectory?.let { NodePackage(it).version }
  val scopedPackageVersions = packageDirectory?.parent?.let(::readScopedPackageVersions).orEmpty()
  return Prisma8CliIdentity(entry, version, attributes.size(), attributes.lastModifiedTime(), scopedPackageVersions)
}

private fun readScopedPackageVersions(nodeModules: Path): Map<String, SemVer?> = try {
  nodeModules.resolve(PRISMA_PACKAGE_SCOPE).listDirectoryEntries().associate { it.name to NodePackage(it).version }
}
catch (_: IOException) {
  emptyMap()
}
