// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.service

import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClientDescriptor
import com.intellij.platform.lsp.api.LspIntegrationProvider
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.lsp.PRISMA_8_LSP_REGISTRY_KEY
import org.intellij.prisma.ide.lsp.Prisma8LspClientDescriptor
import org.intellij.prisma.ide.lsp.PrismaLspClientDescriptor
import org.intellij.prisma.ide.lsp.PrismaLspIntegrationProvider

private const val CONTRACT = "// use prisma-8\nmodel M {}\n"

/**
 * The first line of a Prisma file selects its language server.
 * The tests ask the integration provider which server it starts for a file. They start no server.
 */
class PrismaLspRoutingServiceTest : PrismaServiceTestBase() {
  fun testPrisma7FileGetsPrisma7Server() {
    val file = myFixture.addFileToProject("schema.prisma", "model M {}\n").virtualFile
    assertThat(serversFor(file)).hasSize(1).first().isExactlyInstanceOf(PrismaLspClientDescriptor::class.java)
  }

  fun testContractWithInstalledCliGetsPrisma8Server() {
    myFixture.addFileToProject("node_modules/prisma/dist/prisma.js", "")
    val file = myFixture.addFileToProject("contract.prisma", CONTRACT).virtualFile
    assertThat(serversFor(file)).hasSize(1).first().isExactlyInstanceOf(Prisma8LspClientDescriptor::class.java)
  }

  fun testContractWithoutCliGetsNoServer() {
    val file = myFixture.addFileToProject("contract.prisma", CONTRACT).virtualFile
    assertThat(serversFor(file)).isEmpty()
  }

  fun testContractGetsPrisma7ServerWhenFlagIsOff() {
    Registry.get(PRISMA_8_LSP_REGISTRY_KEY).setValue(false, testRootDisposable)
    myFixture.addFileToProject("node_modules/prisma/dist/prisma.js", "")
    val file = myFixture.addFileToProject("contract.prisma", CONTRACT).virtualFile
    assertThat(serversFor(file)).hasSize(1).first().isExactlyInstanceOf(PrismaLspClientDescriptor::class.java)
  }

  private fun serversFor(file: VirtualFile): List<LspClientDescriptor> {
    val servers = mutableListOf<LspClientDescriptor>()
    val starter = object : LspIntegrationProvider.LspClientStarter {
      override fun ensureClientStarted(descriptor: LspClientDescriptor) {
        servers += descriptor
      }
    }
    PrismaLspIntegrationProvider().fileOpened(project, file, starter)
    return servers
  }
}
