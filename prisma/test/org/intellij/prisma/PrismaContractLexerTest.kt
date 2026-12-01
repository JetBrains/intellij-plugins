// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.LexerTestFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.lexerFixture
import com.intellij.psi.tree.IElementType
import com.intellij.testFramework.junit5.fixture.TestFixtures
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.isPrismaContractText
import org.intellij.prisma.lang.lexer.PrismaLexer
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.junit.jupiter.api.Test

@TestFixtures
class PrismaContractLexerTest {
  private val lexer by lexerFixture(getPrismaTestDataPath() + "/lexer") { PrismaLexer() }

  @Test
  fun testContractTokens() {
    lexer.doTest(
      "// use prisma-8\nmodel naïve-name 'a\\'b' +1 -2.5 NaN Infinityx ! /* */",
      """
        DOUBLE_COMMENT ('// use prisma-8')
        WHITE_SPACE ('\n')
        IDENTIFIER ('model')
        WHITE_SPACE (' ')
        IDENTIFIER ('naïve-name')
        WHITE_SPACE (' ')
        STRING_LITERAL (''a\'b'')
        WHITE_SPACE (' ')
        NUMERIC_LITERAL ('+1')
        WHITE_SPACE (' ')
        NUMERIC_LITERAL ('-2.5')
        WHITE_SPACE (' ')
        NUMERIC_LITERAL ('NaN')
        WHITE_SPACE (' ')
        IDENTIFIER ('Infinityx')
        WHITE_SPACE (' ')
        BAD_CHARACTER ('!')
        WHITE_SPACE (' ')
        BLOCK_COMMENT ('/* */')
      """.trimIndent(),
    )
  }

  /**
   * As in the Prisma 8 tokenizer, a block comment can span lines.
   * A block comment with two asterisks after the slash is a documentation comment, as in a Prisma 7 file.
   * Unlike the Prisma 8 tokenizer, which gives the slash and the asterisk as invalid tokens, an unterminated block comment runs to the end of the file.
   */
  @Test
  fun testContractBlockComments() {
    lexer.doTest(
      "// use prisma-8\n/**\n * doc\n */\nenum A /* x */ {}\n/**/ a /* open\nb",
      """
        DOUBLE_COMMENT ('// use prisma-8')
        WHITE_SPACE ('\n')
        DOC_COMMENT ('/**\n * doc\n */')
        WHITE_SPACE ('\n')
        IDENTIFIER ('enum')
        WHITE_SPACE (' ')
        IDENTIFIER ('A')
        WHITE_SPACE (' ')
        BLOCK_COMMENT ('/* x */')
        WHITE_SPACE (' ')
        { ('{')
        } ('}')
        WHITE_SPACE ('\n')
        BLOCK_COMMENT ('/**/')
        WHITE_SPACE (' ')
        IDENTIFIER ('a')
        WHITE_SPACE (' ')
        BLOCK_COMMENT ('/* open\nb')
      """.trimIndent(),
    )
  }

  @Test
  fun testPrisma7TokensWithoutDirective() {
    lexer.doTest(
      "/// use prisma-8\nmodel 'a' +1",
      """
        TRIPLE_COMMENT ('/// use prisma-8')
        WHITE_SPACE ('\n')
        model ('model')
        WHITE_SPACE (' ')
        BAD_CHARACTER (''')
        IDENTIFIER ('a')
        BAD_CHARACTER (''')
        WHITE_SPACE (' ')
        BAD_CHARACTER ('+')
        NUMERIC_LITERAL ('1')
      """.trimIndent(),
    )
  }

  @Test
  fun testBlankTextBeforeDirective() {
    lexer.doTest(
      "\n  // use prisma-next\n'a'",
      """
        WHITE_SPACE ('\n  ')
        DOUBLE_COMMENT ('// use prisma-next')
        WHITE_SPACE ('\n')
        STRING_LITERAL (''a'')
      """.trimIndent(),
    )
  }

  @Test
  fun testLexerAndParserAgreeOnDirective() {
    // The lexer and the parser decide separately whether a file is a contract, so they must give the same answer
    val prefixes = listOf("", "\n  ", "\t", "\u000B", "\u000C", "\u001C", "\u00A0", "\u2028", "\uFEFF", "x")
    // A line comment of the lexer ends before each of these characters, and the directive check must see the character
    val suffixes = listOf("\u000B", "\u000C", "\u0085", "\u2028", "\u2029", " \u2028", "x")
    val texts = prefixes.map { "$it// use prisma-8\n'a'" } + suffixes.map { "// use prisma-8$it\n'a'" }
    for (text in texts) {
      val lexer = lexer.createLexer()
      lexer.start(text)
      var last: IElementType? = null
      while (lexer.tokenType != null) {
        last = lexer.tokenType
        lexer.advance()
      }
      val lexedAsContract = last == PrismaElementTypes.STRING_LITERAL
      assertThat(lexedAsContract).describedAs("text %s", text.map { it.code }).isEqualTo(isPrismaContractText(text))
    }
  }

  /**
   * The directive forms that the Prisma 8 parser and `@prisma/language-server` accept.
   * Text after the directive and one space does not change the result.
   */
  @Test
  fun testDirectiveForms() {
    val forms = mapOf(
      "// use prisma-8" to true,
      "//use prisma-8" to true,
      "//   use   prisma-8   " to true,
      "// use prisma-8 trailing" to true,
      "// use prisma-8\ttrailing" to true,
      "// use prisma-next" to true,
      "// Use prisma-8" to false,
      "// use Prisma-8" to false,
      "//\tuse prisma-8" to false,
      "// use\tprisma-8" to false,
      "// use prisma-8x" to false,
      "// use prisma-80" to false,
      "/// use prisma-8" to false,
      "/* use prisma-8 */" to false,
      "// header\n// use prisma-8" to false,
    )
    for ((form, contract) in forms) {
      assertThat(isPrismaContractText("$form\nmodel A {}")).describedAs(form).isEqualTo(contract)
    }
  }

  @Test
  fun testDirectiveOnlyAtFileStart() {
    lexer.doTest(
      "model M {}\n// use prisma-8\n'a'",
      """
        model ('model')
        WHITE_SPACE (' ')
        IDENTIFIER ('M')
        WHITE_SPACE (' ')
        { ('{')
        } ('}')
        WHITE_SPACE ('\n')
        DOUBLE_COMMENT ('// use prisma-8')
        WHITE_SPACE ('\n')
        BAD_CHARACTER (''')
        IDENTIFIER ('a')
        BAD_CHARACTER (''')
      """.trimIndent(),
    )
  }

  /**
   * A `// use` comment ends at each line terminator of JFlex, as every other line comment of a Prisma 7 file.
   */
  @Test
  fun testUseCommentEndsAtLineTerminator() {
    for (terminator in listOf('\u000B', '\u000C', '\u0085', '\u2028', '\u2029')) {
      val use = firstToken("// use a${terminator}b")
      val other = firstToken("// any a${terminator}b")
      assertThat(use).describedAs("U+%04X", terminator.code).isEqualTo("// use a")
      assertThat(other).describedAs("U+%04X", terminator.code).isEqualTo("// any a")
    }
  }

  private fun firstToken(text: String): String {
    val lexer = lexer.createLexer()
    lexer.start(text)
    assertThat(lexer.tokenType).isEqualTo(PrismaElementTypes.DOUBLE_COMMENT)
    return text.substring(lexer.tokenStart, lexer.tokenEnd)
  }

  @Test
  fun testBacktickStrings() {
    lexer.doTest(
      "// use prisma-8\nsql`a\nb` `open\n  x\n}\n",
      """
        DOUBLE_COMMENT ('// use prisma-8')
        WHITE_SPACE ('\n')
        IDENTIFIER ('sql')
        STRING_LITERAL ('`a\nb`')
        WHITE_SPACE (' ')
        STRING_LITERAL ('`open\n  x\n')
        } ('}')
        WHITE_SPACE ('\n')
      """.trimIndent(),
    )
  }

  @Test
  fun testUnterminatedBacktickStringEndsAtLineStart() {
    // trimIndent would split the expected text at `\r`
    lexer.doTest(
      "// use prisma-8\n`open\r\n  x\r\n  }",
      listOf(
        "DOUBLE_COMMENT ('// use prisma-8')",
        "WHITE_SPACE ('\\n')",
        "STRING_LITERAL ('`open\r\\n  x\r\\n')",
        "WHITE_SPACE ('  ')",
        "} ('}')",
      ).joinToString("\n"),
    )
  }

  @Test
  fun testCorrectRestart() {
    lexer.checkCorrectRestart("// use prisma-8\nmodel M {\n  id String @default(sql`a\n  b`) // c\n  +Mixin\n  t String @x(`open\n}\n")
    lexer.checkCorrectRestart("model M {\n  id String @default(\"a\") // c\n}\n")
  }

  @Test
  fun testRestartInContract() {
    val text = "// use prisma-8\nmodel M {\n  id 'x' +1\n}\n"
    val all = LexerTestFixture.printTokens(text, 0, lexer.createLexer())

    val probe = lexer.createLexer()
    probe.start(text)
    while (probe.tokenType != null && probe.tokenType != PrismaElementTypes.STRING_LITERAL) probe.advance()
    val offset = probe.tokenStart
    val state = probe.state

    val restarted = lexer.createLexer()
    restarted.start(text, offset, text.length, state)
    val tail = StringBuilder()
    while (restarted.tokenType != null) {
      tail.append(LexerTestFixture.printSingleToken(text, restarted.tokenType!!, restarted.tokenStart, restarted.tokenEnd))
      restarted.advance()
    }
    assertThat(all).endsWith(tail.toString())
    assertThat(tail.toString()).startsWith("STRING_LITERAL (''x'')")
  }
}
