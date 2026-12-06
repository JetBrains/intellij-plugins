// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.service

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspServerNotificationsHandler
import org.assertj.core.api.Assertions.assertThat
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.PublishDiagnosticsParams
import org.eclipse.lsp4j.Range
import org.intellij.prisma.ide.config.PrismaConfigFailure
import org.intellij.prisma.ide.config.serverFailure
import org.intellij.prisma.ide.lsp.PRISMA_8_CONFIG_LOAD_FAILED_CODE
import org.intellij.prisma.ide.lsp.Prisma8Cli
import org.intellij.prisma.ide.lsp.Prisma8LspClientDescriptor
import org.intellij.prisma.ide.lsp.UnservedContract
import org.intellij.prisma.ide.lsp.findPrisma8Cli
import org.intellij.prisma.ide.lsp.findUnservedContract
import java.lang.reflect.Proxy

private const val CONTRACT = "// use prisma-8\nmodel M {}\n"

/**
 * A running Prisma 8 language server ignores a contract that is not in the contract of `prisma.config.ts`.
 * The tests give a server descriptor the diagnostics that a server publishes, and check the banner of such a contract.
 * They start no server. They need files on disk, because the config listener of the plugin reads the path of a config.
 */
class Prisma8UnservedContractServiceTest : PrismaServiceTestBase() {
  fun testNoBannerBeforeServerLoadsProject() {
    addFile("prisma.config.ts")
    val contract = addFile("contract.prisma", CONTRACT)

    assertThat(unserved(serverFor(contract), contract)).isNull()
  }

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

  fun testPublishedDiagnosticsReachDescriptorAndPlatform() {
    val config = addFile("prisma.config.ts")
    val server = serverFor(addFile("contract.prisma", CONTRACT))
    val platformNotifications = mutableListOf<PublishDiagnosticsParams>()
    val handler = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(LspServerNotificationsHandler::class.java)) { _, method, args ->
      if (method.name == "publishDiagnostics") platformNotifications += args.single() as PublishDiagnosticsParams
      null
    } as LspServerNotificationsHandler
    val error = Diagnostic(Range(Position(0, 0), Position(0, 0)), "Cannot load")
    error.setCode(PRISMA_8_CONFIG_LOAD_FAILED_CODE)
    val params = PublishDiagnosticsParams(uriOf(config), listOf(error))

    server.createLsp4jClient(handler).publishDiagnostics(params)

    assertThat(server.configLoadFailure(config)).isEqualTo("Cannot load")
    assertThat(platformNotifications).containsExactly(params)
  }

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

  private fun addFile(path: String, text: String = ""): VirtualFile = myFixture.addFileToProject(path, text).virtualFile

  private fun serverFor(contract: VirtualFile): Prisma8LspClientDescriptor {
    addFile("node_modules/prisma/dist/prisma.js")
    val cli = findPrisma8Cli(project, contract) as Prisma8Cli.Installed
    return Prisma8LspClientDescriptor(project, cli)
  }

  private fun unserved(server: Prisma8LspClientDescriptor, file: VirtualFile): UnservedContract? =
    findUnservedContract(server, file)

  private fun uriOf(file: VirtualFile): String = file.toNioPath().toUri().toString()
}
