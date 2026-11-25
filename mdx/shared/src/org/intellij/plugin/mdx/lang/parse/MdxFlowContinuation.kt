package org.intellij.plugin.mdx.lang.parse

import org.intellij.markdown.parser.constraints.MarkdownConstraints

/** Classifies flow suffixes and retains their Markdown context within a physical line. */
internal class MdxFlowContinuation {
  private val flowStarts = HashMap<Int, Boolean>()
  private val continuations = HashMap<Int, Context>()
  private val suffixStarts = HashMap<Int, Int>()

  fun isFlowStart(source: CharSequence, start: Int): Boolean {
    flowStarts[start]?.let { return it }
    val text = mdxCancellableText(source)
    val starts = ArrayList<Int>()
    var offset = start
    var expressionAllowed = true
    var flow = true
    while (offset < text.length) {
      while (offset < text.length && (text[offset] == ' ' || text[offset] == '\t' || text[offset] == '\r')) offset++
      if (offset == text.length || text[offset] == '\n') break
      val cached = flowStarts[offset]
      if (cached != null && (expressionAllowed || text[offset] != '{')) {
        flow = cached
        break
      }
      when (text[offset]) {
        '<' -> {
          starts.add(offset)
          when (val tag = MdxJsxTagParser(text, offset).advanceTo(text.length)) {
            is MdxJsxTagParser.Result.Complete -> {
              offset = tag.tag.range.endOffset
              expressionAllowed = true
            }
            MdxJsxTagParser.Result.Pending -> break
            MdxJsxTagParser.Result.Invalid -> {
              flow = false
              break
            }
          }
        }
        '{' -> {
          if (!expressionAllowed) {
            flow = false
            break
          }
          starts.add(offset)
          val end = MdxExpressionBoundaryScanner.findExpressionEnd(text, offset, text.length)
          if (end == -1) break
          offset = end
          expressionAllowed = false
        }
        else -> {
          flow = false
          break
        }
      }
    }
    for (candidate in starts) flowStarts[candidate] = flow
    return flow
  }

  fun afterElement(source: CharSequence, end: Int, constraints: MarkdownConstraints, blockIndent: Int): Int? {
    val next = suffixStarts.getOrPut(end) { findSuffixStart(source, end) }
    if (next == -1) return null
    continuations[next] = Context(constraints, blockIndent)
    return next
  }

  private fun findSuffixStart(source: CharSequence, end: Int): Int {
    val text = mdxCancellableText(source)
    var next = end
    while (next < text.length && (text[next] == ' ' || text[next] == '\t' || text[next] == '\r')) next++
    if (next == text.length || text[next] == '\n') return -1
    if (text[next] != '<' && text[next] != '{' || !isFlowStart(text, next)) return -1
    return next
  }

  fun contextAt(offset: Int): Context? = continuations[offset]

  data class Context(val constraints: MarkdownConstraints, val blockIndent: Int)
}

internal class MdxContinuationConstraints(
  val context: MdxFlowContinuation.Context,
  override val charsEaten: Int,
) : MarkdownConstraints by context.constraints
