// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.application.options.CodeStyle
import com.intellij.lang.javascript.modules.InstallNodeModuleAddToDevDependenciesQuickFix
import com.intellij.lang.javascript.modules.RunNpmUpdateQuickFix
import com.intellij.lang.typescript.lsp.TypeScriptLspClientDescriptor
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.customization.LspFormattingSupport
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.formatter.settings.PrismaCodeStyleSettings
import org.intellij.prisma.ide.lsp.PRISMA_8_LSP_REGISTRY_KEY
import org.intellij.prisma.ide.lsp.Prisma8Cli
import org.intellij.prisma.ide.lsp.Prisma8LspClientDescriptor
import org.intellij.prisma.ide.lsp.createInstallFix
import org.intellij.prisma.ide.lsp.findMissingPrisma8Cli
import org.intellij.prisma.ide.lsp.findPrisma8Cli
import org.intellij.prisma.ide.lsp.findUnservedContract
import org.intellij.prisma.ide.lsp.setPrisma8CliBannerDismissed
import org.junit.jupiter.api.Test

private const val CONTRACT = "// use prisma-8\nmodel M {}"
private const val PRISMA_7_SCHEMA = "model M {}"
private const val CLI_ENTRY = "node_modules/prisma/dist/prisma.js"
private const val PRISMA_7_CLI_ENTRY = "node_modules/prisma/build/index.js"

/**
 * The Prisma 8 language server runs only from the CLI that the project installs.
 * The tests cover the search for that CLI, the files that each server supports, and the banner of a missing CLI.
 */
@TestApplication
class Prisma8CliTest {
  private val prisma: PrismaFixture by prismaFixture("")

  @Test
  fun testNearestCliServesTheFile(): Unit = timeoutRunBlocking {
    addFile(CLI_ENTRY)
    addFile("apps/api/$CLI_ENTRY")
    val nested = addFile("apps/api/prisma/contract.prisma", CONTRACT)
    val outer = addFile("apps/web/contract.prisma", CONTRACT)

    assertThat(installedCliDirectory(nested)).isEqualTo(nested.parent.parent)
    assertThat(installedCliDirectory(outer)).isEqualTo(outer.parent.parent.parent)
  }

  @Test
  fun testPackageWithoutEntryHasNoLanguageServer(): Unit = timeoutRunBlocking {
    addFile(PRISMA_7_CLI_ENTRY)
    val file = addFile("contract.prisma", CONTRACT)

    assertThat(readAction { findPrisma8Cli(prisma.fixture.project, file) }).isEqualTo(Prisma8Cli.WithoutLanguageServer)
  }

  @Test
  fun testPackageWithoutEntryDoesNotStopTheSearch(): Unit = timeoutRunBlocking {
    addFile(CLI_ENTRY)
    addFile("apps/api/$PRISMA_7_CLI_ENTRY")
    val file = addFile("apps/api/contract.prisma", CONTRACT)

    assertThat(installedCliDirectory(file)).isEqualTo(file.parent.parent.parent)
  }

  @Test
  fun testMissingCli(): Unit = timeoutRunBlocking {
    val file = addFile("contract.prisma", CONTRACT)

    assertThat(readAction { findPrisma8Cli(prisma.fixture.project, file) }).isEqualTo(Prisma8Cli.Missing)
  }

  @Test
  fun testServerSupportsOnlyContractsOfItsCli(): Unit = timeoutRunBlocking {
    addFile(CLI_ENTRY)
    addFile("apps/api/$CLI_ENTRY")
    val nestedContract = addFile("apps/api/contract.prisma", CONTRACT)
    val outerContract = addFile("apps/web/contract.prisma", CONTRACT)
    val prisma7Schema = addFile("apps/web/schema.prisma", PRISMA_7_SCHEMA)

    val outerServer = descriptorFor(outerContract)
    readAction {
      assertThat(outerServer.isSupportedFile(outerContract)).isTrue()
      assertThat(outerServer.isSupportedFile(nestedContract)).isFalse()
      assertThat(outerServer.isSupportedFile(prisma7Schema)).isFalse()
    }
  }

  @Test
  fun testServerFormatsContractWhenSettingIsOn(): Unit = timeoutRunBlocking {
    addFile(CLI_ENTRY)
    val contract = addFile("contract.prisma", CONTRACT)
    val prisma7Schema = addFile("schema.prisma", PRISMA_7_SCHEMA)
    val server = descriptorFor(contract)
    val formatting = server.lspCustomization.formattingCustomizer as LspFormattingSupport

    // The server returns no edits for a contract outside its config, so the native formatter formats it.
    readAction {
      assertThat(formatting.shouldFormatThisFileExclusivelyByServer(contract, true, false)).isFalse()
    }
    server.diagnosticsReceived(contract)

    readAction {
      assertThat(formatting.shouldFormatThisFileExclusivelyByServer(contract, true, false)).isTrue()
      assertThat(formatting.shouldFormatThisFileExclusivelyByServer(prisma7Schema, true, false)).isFalse()
    }

    val settings = CodeStyle.getSettings(prisma.fixture.project).getCustomSettings(PrismaCodeStyleSettings::class.java)
    settings.RUN_PRISMA_FMT_ON_REFORMAT = false
    Disposer.register(prisma.fixture.testRootDisposable) { settings.RUN_PRISMA_FMT_ON_REFORMAT = true }
    readAction {
      assertThat(formatting.shouldFormatThisFileExclusivelyByServer(contract, true, false)).isFalse()
    }
  }

  @Test
  fun testContractIsMemberAfterDiagnosticsOfServer(): Unit = timeoutRunBlocking {
    addFile(CLI_ENTRY)
    val contract = addFile("contract.prisma", CONTRACT)
    val server = descriptorFor(contract)

    assertThat(server.isMember(contract)).isFalse()
    assertThat(server.diagnosticsReceived(contract)).isTrue()
    assertThat(server.isMember(contract)).isTrue()
    assertThat(server.diagnosticsReceived(contract)).isFalse()
  }

  @Test
  fun testServerGetsDocumentChangesFromPlatform(): Unit = timeoutRunBlocking {
    addFile(CLI_ENTRY)
    val contract = addFile("contract.prisma", CONTRACT)

    // A TypeScript descriptor sends a document change later than the request that follows it.
    // The rename after the inline template then got an answer for the typed name, without `@map`.
    assertThat(descriptorFor(contract)).isNotInstanceOf(TypeScriptLspClientDescriptor::class.java)
  }

  @Test
  fun testNoBannerOfUnservedContractWithoutConfig(): Unit = timeoutRunBlocking {
    addFile(CLI_ENTRY)
    val contract = addFile("contract.prisma", CONTRACT)
    val server = descriptorFor(contract)
    server.diagnosticsPublished("file:///elsewhere/prisma.config.ts", null)

    assertThat(findUnservedContract(server, contract)).isNull()
  }

  @Test
  fun testBannerSuggestsInstallOfDeclaredCli(): Unit = timeoutRunBlocking {
    val packageJson = addFile("package.json", """{"devDependencies": {"prisma": "latest"}}""")
    val file = addFile("prisma/contract.prisma", CONTRACT)

    val missing = readAction { findMissingPrisma8Cli(prisma.fixture.project, file) }!!
    assertThat(missing.packageJson).isEqualTo(packageJson)
    assertThat(missing.isDeclared).isTrue()
    assertThat(createInstallFix(prisma.fixture.project, missing)).isExactlyInstanceOf(RunNpmUpdateQuickFix::class.java)
  }

  @Test
  fun testBannerSuggestsDevDependencyForUndeclaredCli(): Unit = timeoutRunBlocking {
    addFile("package.json", """{"dependencies": {"@prisma/orm-postgres": "latest"}}""")
    val nearest = addFile("apps/api/package.json", """{"name": "api"}""")
    val file = addFile("apps/api/contract.prisma", CONTRACT)

    val missing = readAction { findMissingPrisma8Cli(prisma.fixture.project, file) }!!
    assertThat(missing.packageJson).isEqualTo(nearest)
    assertThat(missing.isDeclared).isFalse()
    assertThat(createInstallFix(prisma.fixture.project, missing))
      .isExactlyInstanceOf(InstallNodeModuleAddToDevDependenciesQuickFix::class.java)
  }

  @Test
  fun testNoBannerForInstalledCli(): Unit = timeoutRunBlocking {
    addFile("package.json", """{"devDependencies": {"prisma": "latest"}}""")
    addFile(CLI_ENTRY)
    assertThat(hasBanner(addFile("contract.prisma", CONTRACT))).isFalse()
  }

  @Test
  fun testNoBannerForOlderPrisma(): Unit = timeoutRunBlocking {
    addFile("package.json", """{"devDependencies": {"prisma": "^7.0.0"}}""")
    addFile(PRISMA_7_CLI_ENTRY)
    assertThat(hasBanner(addFile("contract.prisma", CONTRACT))).isFalse()
  }

  @Test
  fun testNoBannerForPrisma7File(): Unit = timeoutRunBlocking {
    addFile("package.json", "{}")
    assertThat(hasBanner(addFile("schema.prisma", PRISMA_7_SCHEMA))).isFalse()
  }

  @Test
  fun testNoBannerWithoutPackageJson(): Unit = timeoutRunBlocking {
    assertThat(hasBanner(addFile("contract.prisma", CONTRACT))).isFalse()
  }

  @Test
  fun testNoBannerWhenFlagIsOff(): Unit = timeoutRunBlocking {
    addFile("package.json", "{}")
    val file = addFile("contract.prisma", CONTRACT)
    assertThat(hasBanner(file)).isTrue()

    Registry.get(PRISMA_8_LSP_REGISTRY_KEY).setValue(false, prisma.fixture.testRootDisposable)
    assertThat(hasBanner(file)).isFalse()
  }

  @Test
  fun testNoBannerAfterDismissal(): Unit = timeoutRunBlocking {
    addFile("package.json", "{}")
    val file = addFile("contract.prisma", CONTRACT)
    val project = prisma.fixture.project
    assertThat(hasBanner(file)).isTrue()

    Disposer.register(prisma.fixture.testRootDisposable) { setPrisma8CliBannerDismissed(project, false) }
    setPrisma8CliBannerDismissed(project, true)
    assertThat(hasBanner(file)).isFalse()
  }

  private suspend fun addFile(path: String, text: String = ""): VirtualFile = withContext(Dispatchers.EDT) {
    prisma.fixture.addFileToProject(path, text).virtualFile
  }

  private suspend fun installedCliDirectory(file: VirtualFile): VirtualFile? = readAction {
    (findPrisma8Cli(prisma.fixture.project, file) as? Prisma8Cli.Installed)?.directory
  }

  private suspend fun descriptorFor(file: VirtualFile): Prisma8LspClientDescriptor {
    val cli = readAction { findPrisma8Cli(prisma.fixture.project, file) } as Prisma8Cli.Installed
    return Prisma8LspClientDescriptor(prisma.fixture.project, cli)
  }

  private suspend fun hasBanner(file: VirtualFile): Boolean = readAction { findMissingPrisma8Cli(prisma.fixture.project, file) != null }
}
