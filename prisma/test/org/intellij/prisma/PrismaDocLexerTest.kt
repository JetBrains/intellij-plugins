// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.lexer.PrismaDocLexer
import org.junit.jupiter.api.Test

@TestApplication
class PrismaDocLexerTest {
  /**
   * The tokens of a doc comment cover each character of the comment, also a line separator that is not `\n`.
   */
  @Test
  fun testTokensCoverEachCharacter() {
    for (separator in listOf("\t", "\u000B", "\u000C", "\u0085", " ", " ", " ")) {
      val text = "/** a${separator}b\n * c$separator\n$separator* d */"
      val lexer = PrismaDocLexer()
      lexer.start(text)
      val tokens = StringBuilder()
      while (lexer.tokenType != null) {
        tokens.append(text, lexer.tokenStart, lexer.tokenEnd)
        lexer.advance()
      }
      assertThat(tokens.toString()).describedAs("separator %s", separator.map { it.code }).isEqualTo(text)
    }
  }
}
