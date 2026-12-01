// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.openapi.application.EDT
import com.intellij.platform.lsp.api.customization.LspFormattingSupport
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.lsp.PrismaLspClientDescriptor
import org.junit.jupiter.api.Test

@TestApplication
class PrismaLspClientDescriptorTest {
  private val prisma: PrismaFixture by prismaFixture("")

  /**
   * The platform can call the formatting hook without the read lock.
   */
  @Test
  fun testFormattingHookOutsideReadAction(): Unit = timeoutRunBlocking {
    assertThat(formatsByServer("model M {}")).isTrue()
  }

  @Test
  fun testNoServerFormattingOfContract(): Unit = timeoutRunBlocking {
    assertThat(formatsByServer("// use prisma-8\nmodel M {}")).isFalse()
  }

  private suspend fun formatsByServer(text: String): Boolean {
    val file = withContext(Dispatchers.EDT) {
      prisma.fixture.configureByText("schema.prisma", text).virtualFile
    }
    val formatting = PrismaLspClientDescriptor(prisma.fixture.project).lspCustomization.formattingCustomizer as LspFormattingSupport
    return withContext(Dispatchers.Default) {
      formatting.shouldFormatThisFileExclusivelyByServer(file, true, false)
    }
  }
}
