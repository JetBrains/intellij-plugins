// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.ILazyParseableElementTypeBase
import com.intellij.psi.tree.ILightLazyParseableElementType
import com.intellij.psi.tree.IReparseableElementTypeBase
import com.intellij.psi.tree.IReparseableLeafElementType
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.PrismaLanguage
import org.intellij.prisma.lang.psi.DOC_COMMENT
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.junit.jupiter.api.Test

/**
 * The tokens carry the dialect, and the lexer takes its mode from the directive at the start of the file.
 * A block that the platform relexes alone would not see the directive and would get the Prisma 7 tokens.
 * So no Prisma element type may be reparseable or lazy, except the doc comment, which does not use the grammar.
 * The test loads [DOC_COMMENT] itself, because a run of this class alone loads no other Prisma class.
 */
@TestApplication
class PrismaReparseTest {
  @Test
  fun testNoReparseableElementTypes() {
    // Loads the element types of the grammar and of the doc comment. A run of this class alone loads no other Prisma class.
    PrismaElementTypes.MODEL_DECLARATION
    DOC_COMMENT
    // The file element type is lazy too, but it parses the whole file
    val partial = IElementType.enumerate { it.language == PrismaLanguage && it !is IFileElementType && it.isParsedAlone() }
    assertThat(partial).containsExactly(DOC_COMMENT)
  }

  private fun IElementType.isParsedAlone(): Boolean =
    this is IReparseableElementTypeBase || this is IReparseableLeafElementType<*> ||
    this is ILazyParseableElementTypeBase || this is ILightLazyParseableElementType
}
