// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.service

import com.intellij.openapi.application.runReadAction
import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClientDescriptor
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.lsp.PRISMA_8_LSP_REGISTRY_KEY
import org.intellij.prisma.ide.lsp.Prisma8LspClientDescriptor
import org.intellij.prisma.ide.lsp.PrismaLspClientDescriptor
import org.intellij.prisma.ide.lsp.PrismaLspIntegrationProvider
import org.intellij.prisma.service.PrismaServiceFixture.Companion.prismaServiceFixture
import org.junit.jupiter.api.Test

private const val CONTRACT = "// use prisma-8\nmodel M {}\n"

/**
 * The first line of a Prisma file selects its language server.
 * The tests ask the integration provider which server it starts for a file. They start no server.
 */
@TestApplication
class PrismaLspRoutingServiceTest {
  private val prisma by prismaServiceFixture()

  @Test
  fun testPrisma7FileGetsPrisma7Server() {
    val file = prisma.fixture.addFileToProject("schema.prisma", "model M {}\n").virtualFile
    assertThat(serversFor(file)).hasSize(1).first().isExactlyInstanceOf(PrismaLspClientDescriptor::class.java)
  }

  @Test
  fun testContractWithInstalledCliGetsPrisma8Server() {
    prisma.fixture.addFileToProject("node_modules/prisma/dist/prisma.js", "")
    val file = prisma.fixture.addFileToProject("contract.prisma", CONTRACT).virtualFile
    assertThat(serversFor(file)).hasSize(1).first().isExactlyInstanceOf(Prisma8LspClientDescriptor::class.java)
  }

  @Test
  fun testContractWithoutCliGetsNoServer() {
    val file = prisma.fixture.addFileToProject("contract.prisma", CONTRACT).virtualFile
    assertThat(serversFor(file)).isEmpty()
  }

  @Test
  fun testContractGetsPrisma7ServerWhenFlagIsOff() {
    Registry.get(PRISMA_8_LSP_REGISTRY_KEY).setValue(false, prisma.fixture.testRootDisposable)
    prisma.fixture.addFileToProject("node_modules/prisma/dist/prisma.js", "")
    val file = prisma.fixture.addFileToProject("contract.prisma", CONTRACT).virtualFile
    assertThat(serversFor(file)).hasSize(1).first().isExactlyInstanceOf(PrismaLspClientDescriptor::class.java)
  }

  private fun serversFor(file: VirtualFile): List<LspClientDescriptor> {
    val servers = mutableListOf<LspClientDescriptor>()
    val starter = object : LspIntegrationProvider.LspClientStarter {
      override fun ensureClientStarted(descriptor: LspClientDescriptor) {
        servers += descriptor
      }
    }
    runReadAction { PrismaLspIntegrationProvider().fileOpened(prisma.project, file, starter) }
    return servers
  }
}
