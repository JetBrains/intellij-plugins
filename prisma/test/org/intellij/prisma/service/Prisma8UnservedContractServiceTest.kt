// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.service

import com.intellij.openapi.application.runReadAction
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.config.PrismaConfigFailure
import org.intellij.prisma.ide.config.serverFailure
import org.intellij.prisma.ide.lsp.Prisma8Cli
import org.intellij.prisma.ide.lsp.Prisma8LspClientDescriptor
import org.intellij.prisma.ide.lsp.UnservedContract
import org.intellij.prisma.ide.lsp.findPrisma8Cli
import org.intellij.prisma.ide.lsp.findUnservedContract
import org.intellij.prisma.service.PrismaServiceFixture.Companion.prismaServiceFixture
import org.junit.jupiter.api.Test

private const val CONTRACT = "// use prisma-8\nmodel M {}\n"

/**
 * A running Prisma 8 language server ignores a contract that is not in the contract of `prisma.config.ts`.
 * The tests give a server descriptor the diagnostics that a server publishes, and check the banner of such a contract.
 * They start no server. They need files on disk, because the config listener of the plugin reads the path of a config.
 */
@TestApplication
class Prisma8UnservedContractServiceTest {
  private val prisma by prismaServiceFixture()

  @Test
  fun testNoBannerBeforeServerLoadsProject() {
    addFile("prisma.config.ts")
    val contract = addFile("contract.prisma", CONTRACT)

    assertThat(unserved(serverFor(contract), contract)).isNull()
  }

  @Test
  fun testBannerOfContractOutsideConfig() {
    val config = addFile("prisma.config.ts")
    val member = addFile("schema/contract.prisma", CONTRACT)
    val outside = addFile("other/contract.prisma", CONTRACT)
    val server = serverFor(member)

    assertThat(server.diagnosticsPublished(uriOf(config), null)).isTrue()
    server.diagnosticsReceived(member)

    assertThat(unserved(server, member)).isNull()
    assertThat(unserved(server, outside)).isEqualTo(UnservedContract(config, isConfigLoadFailed = false))
  }

  @Test
  fun testBannerOfFailedConfigLoad() {
    val config = addFile("prisma.config.ts")
    val contract = addFile("contract.prisma", CONTRACT)
    val server = serverFor(contract)

    assertThat(server.diagnosticsPublished(uriOf(config), "The first error")).isTrue()
    assertThat(unserved(server, contract)).isEqualTo(UnservedContract(config, isConfigLoadFailed = true))
    assertThat(server.configLoadFailure(config)).isEqualTo("The first error")

    // The same error changes nothing, and another error does.
    assertThat(server.diagnosticsPublished(uriOf(config), "The first error")).isFalse()
    assertThat(server.diagnosticsPublished(uriOf(config), "The second error")).isTrue()
    assertThat(server.configLoadFailure(config)).isEqualTo("The second error")

    // The next load of the config succeeds.
    assertThat(server.diagnosticsPublished(uriOf(config), null)).isTrue()
    assertThat(server.configLoadFailure(config)).isNull()
    assertThat(unserved(server, contract)).isEqualTo(UnservedContract(config, isConfigLoadFailed = false))
  }

  @Test
  fun testBannerTextOfServerFailure() {
    val config = addFile("prisma.config.ts")

    val oneLine = serverFailure(config, "Data type pg/enum declares params without paramKeys.\n")
    assertThat(oneLine.cause).isEqualTo("Data type pg/enum declares params without paramKeys.")
    assertThat(oneLine.details).isNull()
    assertThat(oneLine.source).isEqualTo(PrismaConfigFailure.Source.SERVER)

    val manyLines = serverFailure(config, "Cannot find module 'x'\n  at load (config.ts:1)")
    assertThat(manyLines.cause).isEqualTo("Cannot find module 'x'")
    assertThat(manyLines.details).isEqualTo("Cannot find module 'x'\n  at load (config.ts:1)")

    val longLine = "e".repeat(200)
    assertThat(serverFailure(config, longLine).details).isEqualTo(longLine)
    assertThat(serverFailure(config, "").cause).isNotEmpty()
  }

  private fun addFile(path: String, text: String = ""): VirtualFile = prisma.fixture.addFileToProject(path, text).virtualFile

  private fun serverFor(contract: VirtualFile): Prisma8LspClientDescriptor {
    addFile("node_modules/prisma/dist/prisma.js")
    val cli = runReadAction { findPrisma8Cli(prisma.project, contract) } as Prisma8Cli.Installed
    return Prisma8LspClientDescriptor(prisma.project, cli)
  }

  private fun unserved(server: Prisma8LspClientDescriptor, file: VirtualFile): UnservedContract? =
    runReadAction { findUnservedContract(server, file) }

  private fun uriOf(file: VirtualFile): String = file.toNioPath().toUri().toString()
}
