// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.formatter

import com.intellij.formatting.ASTBlock
import com.intellij.formatting.Block
import com.intellij.formatting.Spacing
import com.intellij.formatting.SpacingBuilder
import com.intellij.lang.ASTNode
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.TokenType.WHITE_SPACE
import com.intellij.psi.formatter.common.AbstractBlock
import com.intellij.psi.tree.TokenSet
import org.intellij.prisma.lang.PrismaDialect
import org.intellij.prisma.lang.psi.PRISMA_BLOCKS
import org.intellij.prisma.lang.psi.PRISMA_COMMENTS
import org.intellij.prisma.lang.psi.PRISMA_KEYWORDS
import org.intellij.prisma.lang.psi.PRISMA_TYPES
import org.intellij.prisma.lang.psi.PrismaElementTypes.ARGUMENTS_LIST
import org.intellij.prisma.lang.psi.PrismaElementTypes.AT
import org.intellij.prisma.lang.psi.PrismaElementTypes.ATAT
import org.intellij.prisma.lang.psi.PrismaElementTypes.BLOCK_ATTRIBUTE
import org.intellij.prisma.lang.psi.PrismaElementTypes.BLOCK_KEYWORD
import org.intellij.prisma.lang.psi.PrismaElementTypes.CAPABILITIES_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.CAPABILITY_KEY
import org.intellij.prisma.lang.psi.PrismaElementTypes.COLON
import org.intellij.prisma.lang.psi.PrismaElementTypes.COMMA
import org.intellij.prisma.lang.psi.PrismaElementTypes.DATASOURCE_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.DOT
import org.intellij.prisma.lang.psi.PrismaElementTypes.DOUBLE_COMMENT
import org.intellij.prisma.lang.psi.PrismaElementTypes.ENUM_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.ENUM_VALUE_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.EQ
import org.intellij.prisma.lang.psi.PrismaElementTypes.FIELD_ATTRIBUTE
import org.intellij.prisma.lang.psi.PrismaElementTypes.FIELD_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.GENERATOR_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.GENERIC_BLOCK_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.IDENTIFIER
import org.intellij.prisma.lang.psi.PrismaElementTypes.LBRACE
import org.intellij.prisma.lang.psi.PrismaElementTypes.LBRACKET
import org.intellij.prisma.lang.psi.PrismaElementTypes.LPAREN
import org.intellij.prisma.lang.psi.PrismaElementTypes.MIXIN_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.MIXIN_INCLUSION
import org.intellij.prisma.lang.psi.PrismaElementTypes.MODEL_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.NAMED_ARGUMENT
import org.intellij.prisma.lang.psi.PrismaElementTypes.NAMESPACE_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.OBJECT_FIELD
import org.intellij.prisma.lang.psi.PrismaElementTypes.OBJECT_LITERAL_EXPRESSION
import org.intellij.prisma.lang.psi.PrismaElementTypes.PATH_EXPRESSION
import org.intellij.prisma.lang.psi.PrismaElementTypes.PLUS
import org.intellij.prisma.lang.psi.PrismaElementTypes.QUEST
import org.intellij.prisma.lang.psi.PrismaElementTypes.RBRACE
import org.intellij.prisma.lang.psi.PrismaElementTypes.RBRACKET
import org.intellij.prisma.lang.psi.PrismaElementTypes.RPAREN
import org.intellij.prisma.lang.psi.PrismaElementTypes.STRING_LITERAL
import org.intellij.prisma.lang.psi.PrismaElementTypes.TAGGED_LITERAL_EXPRESSION
import org.intellij.prisma.lang.psi.PrismaElementTypes.TRIPLE_COMMENT
import org.intellij.prisma.lang.psi.PrismaElementTypes.TYPES_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.TYPE_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.TYPE_REFERENCE
import org.intellij.prisma.lang.psi.PrismaElementTypes.UNSUPPORTED
import org.intellij.prisma.lang.psi.PrismaElementTypes.VIEW_DECLARATION
import org.intellij.prisma.lang.psi.PrismaFileElementType
import com.intellij.psi.tree.TokenSet.create as ts

/**
 * The member regions: the file, a namespace, and the bodies of the blocks.
 */
private val REGIONS = TokenSet.orSet(PRISMA_BLOCKS, ts(PrismaFileElementType))

private val NESTED_BLOCKS = ts(
  MODEL_DECLARATION, TYPE_DECLARATION, VIEW_DECLARATION, ENUM_DECLARATION, GENERIC_BLOCK_DECLARATION,
  NAMESPACE_DECLARATION, TYPES_DECLARATION, CAPABILITIES_DECLARATION, MIXIN_DECLARATION, DATASOURCE_DECLARATION, GENERATOR_DECLARATION,
)

private val LINE_COMMENTS = ts(DOUBLE_COMMENT, TRIPLE_COMMENT)

private enum class MemberCategory { REGULAR, BLOCK_ATTRIBUTE, NESTED_BLOCK }

private class MembersAroundComment(val before: MemberCategory?, val after: MemberCategory?)

/**
 * The spacing of both dialects. The reference is the Prisma 8 formatter (psl-parser/src/format/emit.ts in prisma/orm).
 * Each member goes on its own line, and a blank line in the source stays as one blank line.
 * A blank line goes before a nested block and before a block attribute after a regular member.
 * A member right after its leading comment gets no blank line, and a same-line comment stays after one space.
 *
 * Prisma 7 differs from the reference in four rules of [PrismaDialect].
 * The Prisma 7 language server formats so, and the native formatter matches it:
 * - [PrismaDialect.formatsAsPrisma8] is `false`, so a field attribute after a comment inside a member stays on its line.
 *   In Prisma 8, the attribute goes on its own line.
 * - [PrismaDialect.alwaysBlankLineBetweenTopLevelDeclarations] is `false`, so a top-level declaration gets a blank line only from the source.
 * - [PrismaDialect.keepsBlankLineBetweenBlockAttributes] is `false`, so block attributes form one group without blank lines.
 * - [PrismaDialect.keepsBlankLineAfterLeadingComment] is `true`, so a blank line between a comment and the regular member after it stays.
 */
class PrismaSpacingProcessor(private val block: AbstractBlock, private val context: PrismaFormatBlockContext) {
  private val parent = block.node
  private val dialect = context.dialect

  private val spacingBuilder = SpacingBuilder(context.commonSettings)
    .betweenInside(IDENTIFIER, STRING_LITERAL, TAGGED_LITERAL_EXPRESSION).none()
    .aroundInside(DOT, TAGGED_LITERAL_EXPRESSION).none()
    .aroundInside(DOT, PATH_EXPRESSION).none()
    .aroundInside(ts(DOT, COLON), TYPE_REFERENCE).none()
    .aroundInside(ts(DOT, COLON), MIXIN_INCLUSION).none()
    // A capability key ends at a line break, so a comment inside it stays on its line
    .aroundInside(PRISMA_COMMENTS, CAPABILITY_KEY).spaces(1)
    .aroundInside(DOT, CAPABILITY_KEY).none()
    .betweenInside(IDENTIFIER, ARGUMENTS_LIST, TYPE_REFERENCE).none()
    .afterInside(PLUS, MIXIN_INCLUSION).none()
    .between(TYPE_REFERENCE, ts(QUEST, LBRACKET)).none()
    .between(QUEST, LBRACKET).none()
    .between(RBRACKET, QUEST).none()
    .betweenInside(LBRACE, RBRACE, OBJECT_LITERAL_EXPRESSION).none()
    .afterInside(LBRACE, OBJECT_LITERAL_EXPRESSION).spaces(1)
    .beforeInside(RBRACE, OBJECT_LITERAL_EXPRESSION).spaces(1)
    .beforeInside(COLON, OBJECT_FIELD).none()
    .afterInside(COLON, OBJECT_FIELD).spaces(1)
    .beforeInside(COLON, NAMED_ARGUMENT).none()
    .afterInside(COLON, NAMED_ARGUMENT).spaces(1)
    .withinPair(LPAREN, RPAREN).none()
    .withinPair(LBRACKET, RBRACKET).none()
    .after(ts(AT, ATAT)).none()
    .before(COMMA).none()
    .after(COMMA).spaces(1)
    .around(EQ).spaces(1)
    .between(PATH_EXPRESSION, ARGUMENTS_LIST).none()
    .after(TokenSet.orSet(PRISMA_KEYWORDS, ts(BLOCK_KEYWORD))).spaces(1)
    .between(IDENTIFIER, PRISMA_BLOCKS).spaces(1)
    .between(ts(IDENTIFIER), PRISMA_TYPES).spaces(1)
    .between(TokenSet.orSet(PRISMA_TYPES, ts(IDENTIFIER, FIELD_ATTRIBUTE)), ts(FIELD_ATTRIBUTE)).spaces(1)
    .betweenInside(IDENTIFIER, FIELD_ATTRIBUTE, ENUM_VALUE_DECLARATION).spaces(1)
    .between(UNSUPPORTED, LPAREN).none()

  fun createSpacing(child1: Block?, child2: Block): Spacing? {
    if (parent.elementType == PrismaFileElementType && child1 == null) return lineFeeds(0)
    if (child1 is PrismaAnchorBlock) return none()
    if (child2 is PrismaAnchorBlock) return one()

    val node1 = (child1 as? ASTBlock)?.node
    val node2 = (child2 as? ASTBlock)?.node
    if (node1 != null && node2 != null && parent.elementType in REGIONS) {
      regionSpacing(node1, node2)?.let { return it }
    }
    // Without the line break, the next token becomes a part of the comment
    if (node1 != null && node1.elementType in LINE_COMMENTS) return lineFeeds(1)
    if (dialect.formatsAsPrisma8 && node2 != null) {
      contractMemberSpacing(node2)?.let { return it }
    }
    return spacingBuilder.getSpacing(block, child1, child2)
  }

  /**
   * The spacing before a type or an attribute of a contract member.
   * After a comment in the member, an attribute goes on its own line. Without a comment, the fields of a block have common columns.
   */
  private fun contractMemberSpacing(node: ASTNode): Spacing? {
    val isInField = parent.elementType == FIELD_DECLARATION
    val isAttribute = node.elementType == FIELD_ATTRIBUTE
    val isFieldType = isInField && node.elementType in PRISMA_TYPES
    return when {
      !isAttribute && !isFieldType -> null
      hasCommentBefore(node) -> if (isAttribute) lineFeeds(1) else null
      isInField -> context.contractFieldColumnsOf(parent.treeParent)?.spacesBefore(node)?.let { Spacing.createSpacing(it, it, 0, false, 0) }
      else -> null
    }
  }

  private fun regionSpacing(node1: ASTNode, node2: ASTNode): Spacing? {
    val type2 = node2.elementType
    if (type2 in PRISMA_COMMENTS && !startsLine(node2)) {
      // A same-line comment trails the previous member, `{`, or `}`, after one space.
      // PrismaTrailingSpacesFormatProcessor drops the alignment padding before it.
      return one()
    }
    if (type2 == RBRACE) return lineFeeds(1)
    if (node1.elementType == LBRACE) return lineFeeds(1)

    val previous = generateSequence(node2.treePrev) { it.treePrev }.filter { it.elementType != WHITE_SPACE && !isHeaderComment(it) }
    val sawContent = previous.firstOrNull()?.let { it.elementType != LBRACE } == true
    val ledByComment = previous.firstOrNull()?.let { it.elementType in PRISMA_COMMENTS && startsLine(it) } == true
    // A comment takes the members around it from the table, without a walk over the comments next to it
    val commentMembers = if (type2 in PRISMA_COMMENTS) membersAroundComments[node2] else null
    val lastMember = when {
      commentMembers != null -> commentMembers.before
      else -> previous.takeWhile { it.elementType != LBRACE }.firstOrNull { it.elementType !in PRISMA_COMMENTS }?.let { category(it) }
    }
    val lastWasRegular = lastMember != null && lastMember != MemberCategory.BLOCK_ATTRIBUTE
    val nextMember = if (type2 in PRISMA_COMMENTS) commentMembers?.after else category(node2)
    val betweenBlockAttributes = lastMember == MemberCategory.BLOCK_ATTRIBUTE && nextMember == MemberCategory.BLOCK_ATTRIBUTE
    val blankInSource = (node2.treePrev?.takeIf { it.elementType == WHITE_SPACE }?.let { StringUtil.countNewLines(it.chars) } ?: 0) >= 2
    val keptBlank = blankInSource && sawContent && (dialect.keepsBlankLineBetweenBlockAttributes || !betweenBlockAttributes)

    fun blankWanted(category: MemberCategory?): Boolean = when {
      !sawContent || category == null -> false
      category == MemberCategory.NESTED_BLOCK ->
        dialect.alwaysBlankLineBetweenTopLevelDeclarations || parent.elementType != PrismaFileElementType
      else -> category == MemberCategory.BLOCK_ATTRIBUTE && lastWasRegular
    }

    val blank = if (type2 in PRISMA_COMMENTS) {
      keptBlank || !ledByComment && blankWanted(nextMember)
    }
    else {
      val keptAfterComment = dialect.keepsBlankLineAfterLeadingComment && nextMember != MemberCategory.BLOCK_ATTRIBUTE
      (!ledByComment || keptAfterComment) && keptBlank || !ledByComment && blankWanted(nextMember)
    }
    return lineFeeds(if (blank) 2 else 1)
  }

  /**
   * `true` for a comment on the line of `{`. The comment belongs to the block header, so it is not block content.
   */
  private fun isHeaderComment(node: ASTNode): Boolean =
    node.elementType in PRISMA_COMMENTS && !startsLine(node) &&
    generateSequence(node.treePrev) { it.treePrev }.firstOrNull { it.elementType != WHITE_SPACE }?.elementType == LBRACE

  /**
   * `true` when a comment comes before [node] in its member [parent], at any depth.
   */
  private fun hasCommentBefore(node: ASTNode): Boolean =
    context.countCommentsIn(parent.treeParent, TextRange(parent.startOffset, node.startOffset)) > 0

  /**
   * For each comment of the region: the member before it and the member after it, from one pass over the children.
   * The member before is `null` at the start of the region, and the member after is `null` at its end.
   */
  private val membersAroundComments: Map<ASTNode, MembersAroundComment> by lazy(LazyThreadSafetyMode.NONE) {
    val result = HashMap<ASTNode, MembersAroundComment>()
    val comments = ArrayList<ASTNode>()
    var before: MemberCategory? = null
    var child = parent.firstChildNode
    while (child != null) {
      val type = child.elementType
      if (type in PRISMA_COMMENTS) {
        comments.add(child)
      }
      else if (type != WHITE_SPACE) {
        val after = if (type == RBRACE) null else category(child)
        for (comment in comments) result[comment] = MembersAroundComment(before, after)
        comments.clear()
        before = if (type == LBRACE) null else category(child)
      }
      child = child.treeNext
    }
    for (comment in comments) result[comment] = MembersAroundComment(before, null)
    result
  }

  private fun category(node: ASTNode): MemberCategory = when (node.elementType) {
    in NESTED_BLOCKS -> MemberCategory.NESTED_BLOCK
    BLOCK_ATTRIBUTE -> MemberCategory.BLOCK_ATTRIBUTE
    else -> MemberCategory.REGULAR
  }

  /**
   * `true` when only whitespace with a line break, or the start of the region, comes before [node] in the source.
   */
  private fun startsLine(node: ASTNode): Boolean {
    val prev = node.treePrev ?: return true
    return prev.elementType == WHITE_SPACE && (StringUtil.containsLineBreak(prev.chars) || prev.treePrev == null)
  }

  private fun one(): Spacing = Spacing.createSpacing(1, 1, 0, false, 0)

  private fun none(): Spacing = Spacing.createSpacing(0, 0, 0, false, 0)

  private fun lineFeeds(count: Int): Spacing = Spacing.createSpacing(0, 0, count, false, 0)

  private fun SpacingBuilder.RuleBuilder.spaces(count: Int): SpacingBuilder = spacing(count, count, 0, false, 0)

  private fun SpacingBuilder.RuleBuilder.none(): SpacingBuilder = spacing(0, 0, 0, false, 0)
}
