// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.lang.PsiBuilder
import com.intellij.lang.PsiBuilderFactory
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.lexer.PrismaLexer
import org.intellij.prisma.lang.parser.PrismaParser
import org.intellij.prisma.lang.parser.PrismaParserDefinition
import org.intellij.prisma.lang.parser.PrismaParserUtil
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.intellij.prisma.lang.psi.PrismaFileElementType
import org.junit.jupiter.api.Test

/**
 * A rollback after a keyword restores the token of the lexer, so a keyword predicate is safe in any position of a rule.
 */
@TestApplication
class PrismaParserUtilTest {
  @Test
  fun testKeywordRollback() {
    val builder = builder("// use prisma-8\nmodel M {}")
    val marker = builder.mark()
    assertThat(PrismaParserUtil.keyword(builder, 0, "MODEL")).isTrue()
    marker.rollbackTo()
    assertThat(builder.tokenType).isEqualTo(PrismaElementTypes.IDENTIFIER)
  }

  /**
   * The Prisma 7 lexer gives the keyword token, and the predicate accepts it without a directive.
   */
  @Test
  fun testKeywordToken() {
    val builder = builder("model M {}")
    assertThat(builder.tokenType).isEqualTo(PrismaElementTypes.MODEL)
    val marker = builder.mark()
    assertThat(PrismaParserUtil.keyword(builder, 0, "MODEL")).isTrue()
    marker.rollbackTo()
    assertThat(builder.tokenType).isEqualTo(PrismaElementTypes.MODEL)
  }

  @Test
  fun testMixinHeaderRollback() {
    val builder = builder("// use prisma-8\nmodel mixin M {}")
    val marker = builder.mark()
    assertThat(PrismaParserUtil.mixinHeader(builder, 0, "MODEL")).isTrue()
    marker.rollbackTo()
    assertThat(builder.tokenType).isEqualTo(PrismaElementTypes.IDENTIFIER)
    builder.advanceLexer()
    assertThat(builder.tokenType).isEqualTo(PrismaElementTypes.IDENTIFIER)
  }

  @Test
  fun testBlockKeywordRollback() {
    val builder = builder("// use prisma-8\npolicy p {}")
    val marker = builder.mark()
    assertThat(PrismaParserUtil.blockKeyword(builder, 0)).isTrue()
    marker.rollbackTo()
    assertThat(builder.tokenType).isEqualTo(PrismaElementTypes.IDENTIFIER)
  }

  /**
   * The parser reads the dialect from the tokens. It never reads the text of the file to find the directive.
   */
  @Test
  fun testParserDoesNotReadDirective() {
    val text = """
      // use prisma-8
      model M {
        id Int @id @db.Int
        name String @default("a") @map("n")
        @@index([id, name])
      }
    """.trimIndent()
    val builder = CountingBuilder(PsiBuilderFactory.getInstance().createBuilder(PrismaParserDefinition(), PrismaLexer(), text))
    PrismaParser().parse(PrismaFileElementType, builder)
    assertThat(builder.originalTextReads).isEqualTo(0)
  }

  /**
   * The line rule holds only in a declaration that a Prisma 7 keyword token opens, and it ends with the declaration.
   * A block without a keyword token is not line-bound in a file without the directive, so the rule does not come from the directive.
   */
  @Test
  fun testLineRuleFollowsKeywordToken() {
    val member = "provider =\n  output = \"x\"\n}"
    assertThat(errors("generator g {\n  $member")).containsExactly("Value expected")
    assertThat(errors("// use prisma-8\ngenerator g {\n  $member")).doesNotContain("Value expected")
    assertThat(errors("generator g {\n  a = 1\n}\npolicy p {\n  $member")).doesNotContain("Value expected")
  }

  private fun errors(text: String): List<String> {
    val builder = PsiBuilderFactory.getInstance().createBuilder(PrismaParserDefinition(), PrismaLexer(), text)
    val root = PrismaParser().parse(PrismaFileElementType, builder)
    return SyntaxTraverser.astTraverser(root).filter(PsiErrorElement::class.java).map { it.errorDescription }.toList()
  }

  private class CountingBuilder(private val delegate: PsiBuilder) : PsiBuilder by delegate {
    var originalTextReads = 0

    override fun getOriginalText(): CharSequence {
      originalTextReads++
      return delegate.originalText
    }
  }

  /**
   * A builder at the first token, after the directive when the text has one. The generated parser also reads the token type before a marker.
   */
  private fun builder(text: String): PsiBuilder =
    PsiBuilderFactory.getInstance().createBuilder(PrismaParserDefinition(), PrismaLexer(), text).also { it.tokenType }
}
