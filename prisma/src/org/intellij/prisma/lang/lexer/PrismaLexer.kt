package org.intellij.prisma.lang.lexer

import com.intellij.lexer.FlexAdapter
import com.intellij.lexer.RestartableLexer
import com.intellij.lexer.TokenIterator

/**
 * The editor highlighter can restart the lexer at each token of a contract,
 * because the [_PrismaLexer.CONTRACT] state has no nested context.
 * The tokens after an unterminated backtick string have the [_PrismaLexer.CONTRACT_AFTER_CUT_STRING] state, which is not restartable.
 */
class PrismaLexer : FlexAdapter(_PrismaLexer()), RestartableLexer {
  override fun getStartState(): Int = _PrismaLexer.YYINITIAL

  override fun isRestartableState(state: Int): Boolean = state == _PrismaLexer.YYINITIAL || state == _PrismaLexer.CONTRACT

  override fun start(buffer: CharSequence, startOffset: Int, endOffset: Int, initialState: Int, tokenIterator: TokenIterator?) {
    start(buffer, startOffset, endOffset, initialState)
  }
}