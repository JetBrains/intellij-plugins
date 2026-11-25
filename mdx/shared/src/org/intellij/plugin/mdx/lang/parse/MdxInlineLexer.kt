package org.intellij.plugin.mdx.lang.parse

import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.flavours.gfm.lexer._GFMLexer
import org.intellij.markdown.lexer.GeneratedLexer

/** Splits braces from inline text into separate tokens. */
internal class MdxInlineLexer : GeneratedLexer {
  private val delegate = _GFMLexer()
  private lateinit var text: CharSequence
  private var delegateType: IElementType? = null
  override var tokenStart: Int = 0
    private set
  override var tokenEnd: Int = 0
    private set
  override val state: Int get() = delegate.state

  override fun reset(buffer: CharSequence, start: Int, end: Int, initialState: Int) {
    text = mdxCancellableText(buffer)
    delegate.reset(text, start, end, initialState)
    delegateType = null
    tokenStart = start
    tokenEnd = start
  }

  override fun advance(): IElementType? {
    if (delegateType == null || tokenEnd == delegate.tokenEnd) {
      delegateType = delegate.advance()
      tokenStart = delegate.tokenStart
    }
    else {
      tokenStart = tokenEnd
    }
    tokenEnd = delegate.tokenEnd
    if (delegateType != MarkdownTokenTypes.TEXT) return delegateType
    if (text[tokenStart] == '{' || text[tokenStart] == '}') {
      tokenEnd = tokenStart + 1
      return MdxMarkdownLibTokenTypes.BRACE
    }
    var end = tokenStart
    while (end < tokenEnd && text[end] != '{' && text[end] != '}') {
      end += if (text[end] == '\\' && end + 1 < tokenEnd) 2 else 1
    }
    tokenEnd = end
    return delegateType
  }
}
