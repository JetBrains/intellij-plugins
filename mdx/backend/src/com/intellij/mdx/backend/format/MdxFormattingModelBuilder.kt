package com.intellij.mdx.backend.format

import com.intellij.formatting.ASTBlock
import com.intellij.formatting.Alignment
import com.intellij.formatting.Block
import com.intellij.formatting.ChildAttributes
import com.intellij.formatting.FormattingContext
import com.intellij.formatting.FormattingModel
import com.intellij.formatting.Indent
import com.intellij.formatting.Spacing
import com.intellij.formatting.Wrap
import com.intellij.formatting.WrapType
import com.intellij.formatting.templateLanguages.DataLanguageBlockWrapper
import com.intellij.formatting.templateLanguages.TemplateLanguageBlock
import com.intellij.formatting.templateLanguages.TemplateLanguageBlockFactory
import com.intellij.formatting.templateLanguages.TemplateLanguageFormattingModelBuilder
import com.intellij.lang.ASTNode
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.formatter.DocumentBasedFormattingModel
import com.intellij.psi.formatter.FormatterUtil
import com.intellij.psi.formatter.FormattingDocumentModelImpl
import com.intellij.psi.formatter.common.AbstractBlock
import com.intellij.psi.formatter.xml.SyntheticBlock
import com.intellij.psi.templateLanguages.SimpleTemplateLanguageFormattingModelBuilder
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.xml.XmlTag
import com.intellij.util.text.CharArrayUtil
import org.intellij.plugin.mdx.lang.parse.MdxElementTypes
import org.intellij.plugin.mdx.lang.parse.MdxTokenTypes
import org.intellij.plugin.mdx.lang.template.MdxTemplateElementTypes
import org.intellij.plugins.markdown.injection.MarkdownCodeFenceUtils
import org.intellij.plugins.markdown.lang.MarkdownElementTypes
import org.intellij.plugins.markdown.lang.MarkdownTokenTypeSets
import org.intellij.plugins.markdown.lang.MarkdownTokenTypes
import org.intellij.plugins.markdown.lang.formatter.settings.MarkdownCustomCodeStyleSettings

internal class MdxFormattingModelBuilder : TemplateLanguageFormattingModelBuilder() {
  override fun createTemplateLanguageBlock(node: ASTNode,
                                           wrap: Wrap?,
                                           alignment: Alignment?,
                                           foreignChildren: MutableList<DataLanguageBlockWrapper>?,
                                           codeStyleSettings: CodeStyleSettings): TemplateLanguageBlock {
    if (isWrapEligibleMarkdownText(node, foreignChildren)) {
      return MdxTextWrappingBlock(this, codeStyleSettings, node, wrap, alignment)
    }

    val documentModel = FormattingDocumentModelImpl.createOn(node.psi.containingFile)
    val mdxForeignChildren = filterForeignChildren(node, foreignChildren)
    return MdxBlock(this, codeStyleSettings, node, wrap, alignment, mdxForeignChildren,
                    MdxJsxHtmlPolicy(codeStyleSettings, documentModel))
  }

  private fun isWrapEligibleMarkdownText(node: ASTNode, foreignChildren: List<DataLanguageBlockWrapper>?): Boolean {
    if (node.elementType !== MarkdownTokenTypes.TEXT ||
        node.treeParent?.elementType !== MarkdownElementTypes.PARAGRAPH ||
        !foreignChildren.isNullOrEmpty()) {
      return false
    }

    return !node.isInsideJsx()
  }

  override fun createModel(formattingContext: FormattingContext): FormattingModel {
    val file = formattingContext.containingFile
    val node = formattingContext.psiElement.node
    if (node.elementType === MdxTemplateElementTypes.OUTER_MARKDOWN_CONTENT) {
      return SimpleTemplateLanguageFormattingModelBuilder().createModel(formattingContext)
    }
    // Fall back to a no-op dummy model only while the PSI is transiently broken (e.g. an unbalanced `{`
    // typed before auto-close inserts `}`), where the parser mislabels tokens and the real formatter crashes.
    if (!isMdxPsiComplete(file)) {
      val cs = formattingContext.codeStyleSettings
      return DocumentBasedFormattingModel(createDummyBlock(file.node), formattingContext.project, cs, file.fileType, file)
    }
    return DocumentBasedFormattingModel(getRootBlock(file, file.viewProvider, formattingContext.codeStyleSettings), formattingContext.project, formattingContext.codeStyleSettings, file.fileType, file)
  }

  // Valid leading/trailing whitespace nodes use the real model. Return false only when transiently incomplete
  // MDX PSI (e.g. an unclosed `{`/code fence swallowing a following JSX tag) mislabels non-blank JSX tokens as
  // PsiWhiteSpace, leaving a gap that crashes the formatter.
  private fun isMdxPsiComplete(file: PsiFile): Boolean {
    var child: ASTNode? = file.node?.firstChildNode ?: return true
    while (child != null) {
      if (FormatterUtil.containsWhiteSpacesOnly(child) && !child.chars.isBlank()) {
        // containsWhiteSpacesOnly trusts the node's declared WHITE_SPACE type without checking its actual
        // characters, so a mislabeled node needs its text verified here to be caught.
        return false
      }
      child = child.treeNext
    }
    return true
  }

  override fun dontFormatMyModel(): Boolean {
    return false
  }

  private fun filterForeignChildren(node: ASTNode, foreignChildren: MutableList<DataLanguageBlockWrapper>?): List<DataLanguageBlockWrapper>? {
    if (foreignChildren.isNullOrEmpty() || isSingleInlineJsxParagraph(node)) {
      return null
    }

    val ignoredRanges = mutableSetOf<TextRange>()
    collectIgnoredForeignRanges(node, foreignChildren, ignoredRanges)
    if (ignoredRanges.isEmpty()) {
      return foreignChildren
    }

    val result = mutableListOf<DataLanguageBlockWrapper>()
    for (foreignChild in foreignChildren) {
      if (!isIgnoredForeignChild(foreignChild, ignoredRanges)) {
        result.add(foreignChild)
      }
    }
    return result
  }

  private fun isIgnoredForeignChild(foreignChild: DataLanguageBlockWrapper, ignoredRanges: Set<TextRange>): Boolean {
    return ignoredRanges.any { it.contains(foreignChild.textRange) }
  }

  private fun isSingleInlineJsxParagraph(node: ASTNode): Boolean {
    if (node.elementType !== MarkdownElementTypes.PARAGRAPH) {
      return false
    }

    val jsxElementType = MdxElementTypes.MDX_JSX_TEXT_ELEMENT
    var child = node.firstChildNode
    var jsxChild: ASTNode? = null
    while (child != null) {
      if (!FormatterUtil.containsWhiteSpacesOnly(child)) {
        if (child.elementType !== jsxElementType || jsxChild != null) {
          return false
        }
        jsxChild = child
      }
      child = child.treeNext
    }
    return jsxChild?.textRange == node.textRange
  }

  // Element types whose embedded JavaScript must not be reformatted by the JS formatter: inline
  // JSX/expressions in Markdown text.
  private val ignoredForeignElementTypes = setOf(
    MdxElementTypes.MDX_EXPRESSION,
    MdxElementTypes.MDX_JSX_TEXT_ELEMENT,
  )

  private val esmBlockElementType = MdxElementTypes.MDX_ESM_BLOCK

  /**
   * Single walk collecting every host-tree range whose embedded JavaScript must stay untouched by the JS
   * formatter: a lone inline JSX paragraph, an inline JSX/expression element in Markdown text, or a plain ESM
   * (import/export) statement with no JSX in it. A plain import/export declaration stays opaque because
   * reformatting one can trip a formatter block-covering assertion when multiple ESM statements are packed
   * onto one line with no separating whitespace; an ESM statement whose body actually contains JSX is
   * exempted so e.g. `export function f() { return <div/> }` is formatter-aware like a real .tsx file,
   * matching how real TS/TSX reformats import/export statements without touching the import line itself.
   * A matched node is a boundary (added, not recursed into); the three conditions never overlap since
   * they key off disjoint element types.
   */
  private fun collectIgnoredForeignRanges(node: ASTNode, foreignChildren: List<DataLanguageBlockWrapper>, ranges: MutableSet<TextRange>) {
    var child = node.firstChildNode
    while (child != null) {
      when {
        isSingleInlineJsxParagraph(child) -> ranges.add(child.textRange)
        child.elementType in ignoredForeignElementTypes -> ranges.add(child.textRange)
        child.elementType === esmBlockElementType && !esmBlockContainsJsx(child.textRange, foreignChildren) -> ranges.add(child.textRange)
        else -> collectIgnoredForeignRanges(child, foreignChildren, ranges)
      }
      child = child.treeNext
    }
  }

  private fun esmBlockContainsJsx(esmRange: TextRange, foreignChildren: List<DataLanguageBlockWrapper>): Boolean {
    return foreignChildren.any { esmRange.contains(it.textRange) && containsJsxTag(it) }
  }

  private fun containsJsxTag(foreignChild: DataLanguageBlockWrapper): Boolean {
    val psi = foreignChild.node?.psi ?: return false
    return psi is XmlTag || PsiTreeUtil.findChildOfType(psi, XmlTag::class.java) != null
  }

  /**
   * Markdown's formatter reflows paragraphs by splitting each text token into word-range blocks. Template-language
   * formatting would otherwise expose the entire token as one block, so Reformat Code has nowhere to insert a wrap.
   */
  private class MdxTextWrappingBlock(
    blockFactory: TemplateLanguageBlockFactory,
    settings: CodeStyleSettings,
    node: ASTNode,
    wrap: Wrap?,
    alignment: Alignment?,
  ) : TemplateLanguageBlock(node, wrap, alignment, blockFactory, settings, null) {
    override fun getTemplateTextElementType(): IElementType = MdxTokenTypes.EMBEDDED_JS_CONTENT

    override fun getIndent(): Indent = Indent.getNoneIndent()

    override fun isLeaf(): Boolean = false

    override fun buildChildren(): List<Block> {
      if (!foreignChildren.isNullOrEmpty()) return super.buildChildren()

      val paragraph = (parent as? MdxBlock)?.paragraphWrapping
      return splitTextForWrapping(node.chars).map { range ->
        val absoluteRange = range.shiftRight(node.startOffset)
        MdxTextRangeBlock(node, absoluteRange, paragraph?.before(absoluteRange.startOffset))
      }.toList()
    }

    override fun getSpacing(child1: Block?, child2: Block): Spacing {
      val markdownSettings = settings.getCustomSettings(MarkdownCustomCodeStyleSettings::class.java)
      val maxSpaces = if (markdownSettings.FORCE_ONE_SPACE_BETWEEN_WORDS) 1 else Integer.MAX_VALUE
      return Spacing.createSpacing(1, maxSpaces, 0, markdownSettings.KEEP_LINE_BREAKS_INSIDE_TEXT_BLOCKS, 0)
    }
  }

  private class MdxTextRangeBlock(node: ASTNode, private val range: TextRange, wrap: Wrap?) : AbstractBlock(node, wrap, null) {
    override fun getTextRange(): TextRange = range

    override fun buildChildren(): List<Block> = emptyList()

    override fun getSpacing(child1: Block?, child2: Block): Spacing? = null

    override fun getIndent(): Indent = Indent.getNoneIndent()

    override fun isLeaf(): Boolean = true
  }

  private class MdxBlock(blockFactory: TemplateLanguageBlockFactory,
                         settings: CodeStyleSettings,
                         node: ASTNode,
                         wrap: Wrap?,
                         alignment: Alignment?,
                         foreignChildren: List<DataLanguageBlockWrapper>?,
                         private val myJsxPolicy: MdxJsxHtmlPolicy) : TemplateLanguageBlock(node, wrap, alignment, blockFactory,
                                                                                         settings, foreignChildren) {

    val paragraphWrapping by lazy {
      val markdownSettings = settings.getCustomSettings(MarkdownCustomCodeStyleSettings::class.java)
      if (myNode.elementType === MarkdownElementTypes.PARAGRAPH && markdownSettings.WRAP_TEXT_IF_LONG && !myNode.isInsideJsx()) {
        MdxParagraphWrapping(myNode)
      }
      else {
        null
      }
    }

    override fun createChildWrap(child: ASTNode): Wrap? {
      val paragraph = paragraphWrapping ?: return super.createChildWrap(child)
      return when (child.elementType) {
        // The word ranges wrap text. Inline MDX can become flow syntax at the start of a line.
        MarkdownTokenTypes.TEXT, MdxElementTypes.MDX_EXPRESSION, MdxElementTypes.MDX_JSX_TEXT_ELEMENT -> null
        else -> paragraph.before(child.startOffset)
      }
    }

    private val computedTextRange by lazy {
      val range = myNode.textRange
      val isListMarker = myNode.elementType in MarkdownTokenTypeSets.LIST_MARKERS
      if (!isMarkdownListNode(myNode) && !isListMarker) return@lazy range

      val text = myNode.psi.containingFile.viewProvider.document?.immutableCharSequence ?: return@lazy range
      val start = CharArrayUtil.shiftForward(text, range.startOffset, range.endOffset, " \t")
      val end = if (isListMarker) CharArrayUtil.shiftBackward(text, start, range.endOffset - 1, " \t") + 1 else range.endOffset
      if (start < end) TextRange(start, end) else range
    }

    override fun getTextRange(): TextRange = computedTextRange

    override fun getTemplateTextElementType(): IElementType {
      return MdxTokenTypes.EMBEDDED_JS_CONTENT
    }

    override fun getIndent(): Indent? {
      getListItemChildIndent()?.let { return it }
      if (myNode.elementType in MarkdownTokenTypeSets.LISTS || myNode.elementType === MarkdownElementTypes.BLOCK_QUOTE) {
        val tag = getForeignBlockParent()?.node?.psi as? XmlTag
        if (tag != null && myJsxPolicy.indentChildrenOf(tag)) return Indent.getNormalIndent()
      }
      if (MarkdownCodeFenceUtils.isCodeFence(myNode)) {
        val flowType = MdxElementTypes.MDX_JSX_FLOW_ELEMENT
        var ancestor = myNode.treeParent
        while (ancestor != null) {
          if (ancestor.elementType === flowType) return Indent.getNormalIndent()
          ancestor = ancestor.treeParent
        }
      }
      return Indent.getNoneIndent()
    }

    private fun getListItemChildIndent(): Indent? {
      val parentItem = myNode.treeParent?.takeIf { it.elementType === MarkdownElementTypes.LIST_ITEM } ?: return null
      val isParagraph = myNode.elementType === MarkdownElementTypes.PARAGRAPH
      if (!isParagraph && myNode.elementType !in MarkdownTokenTypeSets.LISTS && getForeignBlockParent() == null) return null
      val document = myNode.psi.containingFile.viewProvider.document ?: return null
      val checkbox = if (isParagraph) parentItem.findChildByType(MarkdownTokenTypes.CHECK_BOX) else null
      val contentStart = if (checkbox != null && document.getLineNumber(checkbox.startOffset) == document.getLineNumber(myNode.startOffset)) {
        checkbox
      }
      else {
        myNode
      }
      val indent = contentColumn(contentStart, document) - contentColumn(parentItem, document)
      // Paragraphs start after the marker. Apply their offset to continuation lines too.
      return Indent.getIndent(Indent.Type.SPACES, indent.coerceAtLeast(0), false, true)
    }

    private fun contentColumn(node: ASTNode, document: Document): Int {
      val text = document.immutableCharSequence
      val offset = CharArrayUtil.shiftForward(text, node.startOffset, " \t")
      val lineStart = document.getLineStartOffset(document.getLineNumber(offset))
      // Markdown uses tab stops every four columns.
      var column = 0
      for (index in lineStart..<offset) {
        column += if (text[index] == '\t') 4 - column % 4 else 1
      }
      return column
    }

    override fun isLeaf(): Boolean {
      if (myNode.elementType === MarkdownElementTypes.LINK_DEFINITION) {
        return true
      }
      // The Markdown parser represents block quote continuation markers (`>`) as whitespace nodes. The
      // template formatter normally omits whitespace-only children, which leaves those markers uncovered
      // when it is asked for indentation while hard-wrapping a quoted line. Keep the quote opaque instead:
      // Markdown's enter handler still adds the continuation marker after the indentation is calculated.
      if (myNode.elementType === MarkdownElementTypes.BLOCK_QUOTE) {
        return true
      }
      // A code fence is opaque to the formatter (its body is reformatted by MdxCodeFencePostFormatProcessor),
      // which also avoids tripping the "nonempty text is not covered by block" assertion when a
      // less-indented body line is mis-lexed so its leading chars land in a non-blank whitespace token.
      if (MarkdownCodeFenceUtils.isCodeFence(myNode)) {
        return true
      }
      return super.isLeaf()
    }

    override fun getSpacing(child1: Block?, child2: Block): Spacing? {
      // Lists inside JSX follow the body indentation. Other lists preserve their spacing.
      if (isMarkdownListNode(myNode) && getForeignBlockParent() == null) {
        return Spacing.getReadOnlySpacing()
      }
      // MDX's own block tree never consults MarkdownSpacingBuilder, so its "single blank line after front
      // matter" rule never fires here; without this the gap can grow on repeated reformat instead of settling.
      if ((child1 as? ASTBlock)?.node?.elementType === MarkdownElementTypes.FRONT_MATTER_HEADER) {
        return createBlankLineAfterFrontMatterSpacing()
      }
      if (child1 != null && child2 is MdxBlock && child2.shouldWrapBeforeClosingTag()) {
        return createLineBreakSpacing()
      }
      return super.getSpacing(child1, child2)
    }

    override fun getLeftNeighborSpacing(leftNeighbor: Block?, parent: DataLanguageBlockWrapper, thisBlockIndex: Int): Spacing? {
      if (leftNeighbor != null && shouldWrapBeforeClosingTag(parent)) {
        return createLineBreakSpacing()
      }
      return super.getLeftNeighborSpacing(leftNeighbor, parent, thisBlockIndex)
    }

    override fun getChildAttributes(newChildIndex: Int): ChildAttributes {
      // A new line inside a JSX flow element's body (e.g. Enter after a nested code fence) indents one level
      // under the opening tag; other blocks defer, preserving the caret line's existing indentation.
      return if (myNode.elementType === MdxElementTypes.MDX_JSX_FLOW_ELEMENT) {
        ChildAttributes(Indent.getNormalIndent(), null)
      }
      else {
        ChildAttributes(Indent.getNoneIndent(), null)
      }
    }

    private fun getForeignBlockParent(): DataLanguageBlockWrapper? {
      var foreignBlockParent: DataLanguageBlockWrapper? = null
      var parent = parent
      while (parent != null) {
        if (parent is DataLanguageBlockWrapper && parent.original !is SyntheticBlock) {
          foreignBlockParent = parent
          break
        }
        parent = parent.parent
      }
      return foreignBlockParent
    }

    private fun isMarkdownListNode(node: ASTNode): Boolean {
      return node.elementType === MarkdownElementTypes.LIST_ITEM || node.elementType in MarkdownTokenTypeSets.LISTS
    }

    // A closing tag lives in the host tree as its own MDX_JSX_CLOSING_ELEMENT block, separate from the
    // continuous foreign XmlTag block a real .tsx file's closing tag is part of — so unlike a real .tsx file,
    // it doesn't automatically inherit a line break from a child tag that wrapped. Mirror what the same JSX
    // policy would decide for a continuous tree: wrap before the closing tag iff at least one subtag would
    // itself force its own line (matches real TSX, e.g. `<div><span>a</span></div>` stays on one line, but
    // `<div><span>a</span><div>b</div></div>` puts `<div>b</div>` and the closing `</div>` on their own lines).
    private fun shouldWrapBeforeClosingTag(parent: DataLanguageBlockWrapper? = getForeignBlockParent()): Boolean {
      if (myNode.elementType !== MdxElementTypes.MDX_JSX_CLOSING_ELEMENT) {
        return false
      }
      val parentTag = parent?.node?.psi as? XmlTag ?: return false
      return parentTag.subTags.any { myJsxPolicy.getWrappingTypeForTagBegin(it) == WrapType.ALWAYS }
    }

    private fun createLineBreakSpacing(): Spacing {
      return Spacing.createSpacing(0, 0, 1, true, myJsxPolicy.keepBlankLines)
    }

    // Mirrors MarkdownSpacingBuilder's own (module-internal, so not reusable here) rule enforcing exactly one
    // blank line after front matter; keepLineBreaks=false/keepBlankLines=0 makes the target fixed, not a floor.
    private fun createBlankLineAfterFrontMatterSpacing(): Spacing {
      return Spacing.createSpacing(0, 0, 2, false, 0)
    }
  }
}

private class MdxParagraphWrapping(paragraph: ASTNode) {
  private val text = paragraph.chars
  private val paragraphStart = paragraph.startOffset
  private val firstWord = CharArrayUtil.shiftForward(text, 0, PARAGRAPH_WHITESPACE)
  private val wrap = Wrap.createWrap(WrapType.NORMAL, true)

  fun before(offset: Int): Wrap? {
    val start = offset - paragraphStart
    if (start <= firstWord || start >= text.length || text[start - 1] !in PARAGRAPH_WHITESPACE) return null

    val end = CharArrayUtil.shiftForwardUntil(text, start, PARAGRAPH_WHITESPACE)
    val word = text.subSequence(start, end)
    val orderedMarker = word.length in 2..10 && word.last() in ".)" && word.dropLast(1).all { it in '0'..'9' }
    if (orderedMarker || word.all { it.isAsciiPunctuation() }) return null
    return wrap
  }
}

private fun ASTNode.isInsideJsx(): Boolean {
  return generateSequence(treeParent) { it.treeParent }.any {
    it.elementType === MdxElementTypes.MDX_JSX_FLOW_ELEMENT || it.elementType === MdxElementTypes.MDX_JSX_TEXT_ELEMENT
  }
}

private fun Char.isAsciiPunctuation(): Boolean = this in '!'..'/' || this in ':'..'@' || this in '['..'`' || this in '{'..'~'

private const val PARAGRAPH_WHITESPACE = " \t\n"

private fun splitTextForWrapping(text: CharSequence): Sequence<TextRange> = sequence {
  var start = -1
  var length = -1
  for ((index, char) in text.withIndex()) {
    if (char in PARAGRAPH_WHITESPACE) {
      if (length > 0) {
        yield(TextRange.from(start, length))
      }
      start = -1
      length = -1
    }
    else {
      if (start == -1) {
        start = index
        length = 0
      }
      length++
    }
  }
  if (length > 0) {
    yield(TextRange.from(start, length))
  }
}
