package org.intellij.plugin.mdx.lang.parse

import org.intellij.markdown.parser.LookaheadText
import org.intellij.markdown.parser.MarkerProcessor
import org.intellij.markdown.parser.ProductionHolder
import org.intellij.markdown.parser.constraints.MarkdownConstraints
import org.intellij.markdown.parser.markerblocks.MarkerBlock
import org.intellij.markdown.parser.markerblocks.MarkerBlockProvider
import org.intellij.markdown.parser.sequentialparsers.SequentialParser

internal class MdxBlockProvider(
  private val ownership: MdxMarkdownOwnership,
  private val continuation: MdxFlowContinuation,
) : MarkerBlockProvider<MarkerProcessor.StateInfo> {
  override fun createMarkerBlocks(pos: LookaheadText.Position,
                                  productionHolder: ProductionHolder,
                                  stateInfo: MarkerProcessor.StateInfo): List<MarkerBlock> {
    val start = findStart(pos, stateInfo.currentConstraints) ?: return emptyList()
    val lineText = pos.currentLineFromPosition
    val localText = lineText.subSequence(start.offsetInLine, lineText.length)
    val absoluteStart = pos.offset + start.offsetInLine
    val context = (stateInfo.currentConstraints as? MdxContinuationConstraints)?.context
    val constraints = context?.constraints ?: stateInfo.currentConstraints
    val blockIndent = context?.blockIndent ?: (pos.offsetInCurrentLine + start.offsetInLine)
    var initialLength = localText.length
    val immediateBlock = when (start.kind) {
      MdxBlockKind.ESM -> {
        val block = MdxEsmScanner.scanBlock(localText, 0)
        if (block != null && block.terminated && localText.subSequence(block.range.endOffset, localText.length).isBlank()) {
          ImmediateBlock(
            MdxMarkdownLibElementTypes.MDX_ESM_BLOCK,
            MdxBlockNodeFactory.createEsmNodes(block, absoluteStart, includeRoot = false),
          )
        }
        else null
      }
      MdxBlockKind.JSX -> null
      MdxBlockKind.EXPRESSION -> {
        val expressionEnd = MdxExpressionBoundaryScanner.findExpressionEnd(localText, 0, localText.length)
        if (expressionEnd != -1) initialLength = expressionEnd
        if (expressionEnd != -1 && localText.subSequence(expressionEnd, localText.length).isBlank()) {
          ImmediateBlock(
            MdxMarkdownLibElementTypes.MDX_EXPRESSION,
            listOf(SequentialParser.Node(absoluteStart..absoluteStart + expressionEnd, MdxMarkdownLibTokenTypes.EMBEDDED_JS_CONTENT)),
          )
        }
        else null
      }
    }
    if (immediateBlock != null) {
      return listOf(
        ImmediateMdxBlockMarkerBlock(
          constraints,
          productionHolder,
          immediateBlock.type,
          immediateBlock.children,
        ),
      )
    }
    val marker = when (start.kind) {
      MdxBlockKind.JSX -> MdxJsxBlockMarkerBlock(
        constraints,
        ownership,
        productionHolder,
        absoluteStart,
        blockIndent,
        MdxJsxScanner.openingElementIdentity(localText, 0),
        pos.originalText,
        localText.subSequence(0, start.jsxLength ?: localText.length),
        continuation,
      )
      MdxBlockKind.ESM -> MdxOpaqueBlockMarkerBlock.esm(
        constraints,
        productionHolder,
        absoluteStart,
        pos.originalText,
        localText,
      )
      MdxBlockKind.EXPRESSION -> MdxOpaqueBlockMarkerBlock.expression(
        constraints,
        productionHolder,
        absoluteStart,
        pos.originalText,
        localText.subSequence(0, initialLength),
        continuation,
        blockIndent,
      )
    }
    return listOf(marker)
  }

  override fun interruptsParagraph(pos: LookaheadText.Position, constraints: MarkdownConstraints): Boolean {
    return when (findStart(pos, constraints)?.kind) {
      null, MdxBlockKind.ESM -> false
      MdxBlockKind.JSX, MdxBlockKind.EXPRESSION -> true
    }
  }

  private fun findStart(pos: LookaheadText.Position, constraints: MarkdownConstraints): StartInfo? {
    if (!MarkerBlockProvider.isStartOfLineWithConstraints(pos, constraints)) {
      return null
    }
    val text = pos.currentLineFromPosition
    val offset = MarkerBlockProvider.passSmallIndent(text)
    if (offset >= text.length) {
      return null
    }
    return when {
      constraints.types.isEmpty() && MdxEsmScanner.isLineStart(text, offset) ->
        StartInfo(offset, MdxBlockKind.ESM)
      text[offset] == '<' -> findJsxStart(text, offset, pos.originalText, pos.offset + offset)
      text[offset] == '{' && continuation.isFlowStart(pos.originalText, pos.offset + offset) ->
        StartInfo(offset, MdxBlockKind.EXPRESSION)
      else -> null
    }
  }

  private fun findJsxStart(text: CharSequence, offset: Int, source: CharSequence, absoluteStart: Int): StartInfo? {
    if (!MdxJsxScanner.isLineStartJsx(text, offset)) {
      return null
    }

    val localText = text.subSequence(offset, text.length)
    val element = MdxJsxScanner.scanJsxElement(localText, 0)
    if (element == null || element.termination == MdxJsxScanner.Termination.UNTERMINATED ||
        localText.subSequence(element.range.endOffset, localText.length).isBlank()) {
      return StartInfo(offset, MdxBlockKind.JSX)
    }
    if (!continuation.isFlowStart(source, absoluteStart)) return null
    val length = element.takeIf { it.termination == MdxJsxScanner.Termination.MATCHED }?.range?.endOffset
    return StartInfo(offset, MdxBlockKind.JSX, length)
  }

  private data class StartInfo(val offsetInLine: Int, val kind: MdxBlockKind, val jsxLength: Int? = null)

  private data class ImmediateBlock(val type: org.intellij.markdown.IElementType, val children: List<SequentialParser.Node>)
}

private enum class MdxBlockKind {
  JSX,
  ESM,
  EXPRESSION
}
