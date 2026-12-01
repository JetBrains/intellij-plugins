// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.openapi.application.ApplicationManager
import com.intellij.platform.lsp.api.customization.LspFormattingSupport
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.lsp.PrismaLspClientDescriptor

class PrismaLspClientDescriptorTest : PrismaTestCase("") {
  /**
   * The platform can call the formatting hook without the read lock.
   */
  fun testFormattingHookOutsideReadAction() {
    assertThat(formatsByServer("model M {}")).isTrue()
  }

  fun testNoServerFormattingOfContract() {
    assertThat(formatsByServer("// use prisma-8\nmodel M {}")).isFalse()
  }

  private fun formatsByServer(text: String): Boolean {
    val file = myFixture.configureByText("schema.prisma", text).virtualFile
    val formatting = PrismaLspClientDescriptor(project).lspCustomization.formattingCustomizer as LspFormattingSupport
    // A pooled thread has no read lock, and the EDT of the test has one.
    return ApplicationManager.getApplication().executeOnPooledThread<Boolean> {
      formatting.shouldFormatThisFileExclusivelyByServer(file, true, false)
    }.get()
  }
}
