// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.platform.lsp.api.customization.LspFormattingSupport
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.lsp.PrismaLspClientDescriptor

class PrismaLspClientDescriptorTest : PrismaTestCase("") {
  fun testServerFormattingOfPrisma7File() {
    assertThat(formatsByServer("model M {}")).isTrue()
  }

  fun testNoServerFormattingOfContract() {
    assertThat(formatsByServer("// use prisma-8\nmodel M {}")).isFalse()
  }

  private fun formatsByServer(text: String): Boolean {
    val file = myFixture.configureByText("schema.prisma", text).virtualFile
    val formatting = PrismaLspClientDescriptor(project).lspCustomization.formattingCustomizer as LspFormattingSupport
    return formatting.shouldFormatThisFileExclusivelyByServer(file, true, false)
  }
}
