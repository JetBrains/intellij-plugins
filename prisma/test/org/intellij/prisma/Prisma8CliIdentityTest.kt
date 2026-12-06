// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.lsp.readPrisma8CliIdentity
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import kotlin.io.path.createParentDirectories
import kotlin.io.path.deleteExisting
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.setLastModifiedTime
import kotlin.io.path.writeText

/**
 * A Prisma 8 language server restarts only when the identity of its CLI on the disk changes.
 * The tests cover what a package manager does to an installed CLI, and what leaves the identity as it is.
 */
@TestApplication
class Prisma8CliIdentityTest {
  @TempDir
  lateinit var projectDirectory: Path

  private val packageJson: Path get() = projectDirectory.resolve("node_modules/prisma/package.json")
  private val entry: Path get() = projectDirectory.resolve("node_modules/prisma/dist/prisma.js")

  @Test
  fun testUnchangedCliKeepsIdentity() {
    install("8.0.0", "cli")
    val started = readPrisma8CliIdentity(entry)

    // A change next to the CLI is not a change of the CLI.
    projectDirectory.resolve("package.json").writeText("""{"name": "app"}""")
    assertThat(readPrisma8CliIdentity(entry)).isEqualTo(started)
    assertThat(started.version?.rawVersion).isEqualTo("8.0.0")
  }

  @Test
  fun testUpdatedCliHasAnotherIdentity() {
    install("8.0.0", "cli")
    val started = readPrisma8CliIdentity(entry)

    install("8.10.0", "newer cli")
    assertThat(readPrisma8CliIdentity(entry)).isNotEqualTo(started)
  }

  @Test
  fun testAnotherVersionWithEqualEntryHasAnotherIdentity() {
    install("8.0.0", "cli")
    val started = readPrisma8CliIdentity(entry)

    // Some package managers give each installed file the same modification time.
    install("8.10.0", "cli", started.modificationTime)
    val updated = readPrisma8CliIdentity(entry)
    assertThat(updated.size).isEqualTo(started.size)
    assertThat(updated.modificationTime).isEqualTo(started.modificationTime)
    assertThat(updated).isNotEqualTo(started)
  }

  @Test
  fun testCompletedInstallOfSameVersionHasAnotherIdentity() {
    install("8.0.0", "cl")
    val started = readPrisma8CliIdentity(entry)

    install("8.0.0", "cli")
    assertThat(readPrisma8CliIdentity(entry)).isNotEqualTo(started)
  }

  @Test
  fun testRemovedCliHasAnotherIdentity() {
    install("8.0.0", "cli")
    val started = readPrisma8CliIdentity(entry)

    entry.deleteExisting()
    val removed = readPrisma8CliIdentity(entry)
    assertThat(removed).isNotEqualTo(started)
    assertThat(removed.size).isNull()
    assertThat(removed.version).isNull()
    // A server that started without the entry does not restart until the entry is back.
    assertThat(readPrisma8CliIdentity(entry)).isEqualTo(removed)
  }

  @Test
  fun testUpdatedScopedPackageGivesAnotherIdentity() {
    install("8.0.0", "cli")
    installScopedPackage("orm-postgres", "8.0.0-rc.23")
    val started = readPrisma8CliIdentity(entry)
    assertThat(started.scopedPackageVersions.mapValues { it.value?.rawVersion }).isEqualTo(mapOf("orm-postgres" to "8.0.0-rc.23"))
    assertThat(readPrisma8CliIdentity(entry)).isEqualTo(started)

    installScopedPackage("orm-postgres", "8.0.0-rc.28")
    assertThat(readPrisma8CliIdentity(entry)).isNotEqualTo(started)
  }

  @Test
  fun testNewScopedPackageGivesAnotherIdentity() {
    install("8.0.0", "cli")
    val started = readPrisma8CliIdentity(entry)
    assertThat(started.scopedPackageVersions).isEmpty()

    installScopedPackage("orm-postgres", "8.0.0-rc.28")
    assertThat(readPrisma8CliIdentity(entry)).isNotEqualTo(started)
  }

  private fun installScopedPackage(name: String, version: String) {
    projectDirectory.resolve("node_modules/@prisma/$name/package.json").createParentDirectories()
      .writeText("""{"name": "@prisma/$name", "version": "$version"}""")
  }

  private fun install(version: String, entryText: String, modificationTime: FileTime? = null) {
    packageJson.createParentDirectories().writeText("""{"name": "prisma", "version": "$version"}""")
    entry.createParentDirectories().writeText(entryText)
    if (modificationTime != null) entry.setLastModifiedTime(modificationTime)
    check(modificationTime == null || entry.getLastModifiedTime() == modificationTime)
  }
}
