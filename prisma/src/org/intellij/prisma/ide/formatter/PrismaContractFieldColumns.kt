// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.formatter

import com.intellij.lang.ASTNode
import com.intellij.psi.TokenType.WHITE_SPACE
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import org.intellij.prisma.lang.psi.PRISMA_COMMENTS
import org.intellij.prisma.lang.psi.PRISMA_TYPES
import org.intellij.prisma.lang.psi.PrismaElementTypes.AT
import org.intellij.prisma.lang.psi.PrismaElementTypes.COLON
import org.intellij.prisma.lang.psi.PrismaElementTypes.COMMA
import org.intellij.prisma.lang.psi.PrismaElementTypes.DOT
import org.intellij.prisma.lang.psi.PrismaElementTypes.EQ
import org.intellij.prisma.lang.psi.PrismaElementTypes.FIELD_ATTRIBUTE
import org.intellij.prisma.lang.psi.PrismaElementTypes.FIELD_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.IDENTIFIER
import org.intellij.prisma.lang.psi.PrismaElementTypes.LBRACE
import org.intellij.prisma.lang.psi.PrismaElementTypes.LBRACKET
import org.intellij.prisma.lang.psi.PrismaElementTypes.LPAREN
import org.intellij.prisma.lang.psi.PrismaElementTypes.PLUS
import org.intellij.prisma.lang.psi.PrismaElementTypes.QUEST
import org.intellij.prisma.lang.psi.PrismaElementTypes.RBRACE
import org.intellij.prisma.lang.psi.PrismaElementTypes.RBRACKET
import org.intellij.prisma.lang.psi.PrismaElementTypes.RPAREN
import org.intellij.prisma.lang.psi.PrismaElementTypes.STRING_LITERAL
import org.intellij.prisma.lang.psi.PrismaElementTypes.TYPE_REFERENCE

/**
 * The columns of the field rows of a contract block, counted from the start of a row.
 * The types of all rows start at [typeColumn], and the first attributes at [attributeColumn].
 * As in the Prisma 8 formatter (`alignmentColumns` of psl-parser/src/format/emit.ts in prisma/orm), the widest row sets the columns,
 * and a row with a comment inside does not count.
 *
 * The columns come from the tokens, not from an `Alignment` of the platform. The platform repeats its pass for each row
 * that is wider than the row before it, and after a limit it reports an error and leaves the row without alignment.
 */
class PrismaContractFieldColumns private constructor(private val typeColumn: Int, private val attributeColumn: Int) {
  /**
   * The number of spaces before [node], a type or the first attribute of a field, or `null` for another node.
   * A row that does not count can be wider than the column, so there is always one space.
   */
  fun spacesBefore(node: ASTNode): Int? {
    val field = node.treeParent
    val nameWidth = field.findChildByType(IDENTIFIER)?.textLength ?: return null
    if (node.elementType in PRISMA_TYPES) return maxOf(typeColumn - nameWidth, 1)
    if (node.elementType != FIELD_ATTRIBUTE || field.findChildByType(FIELD_ATTRIBUTE) != node) return null
    val type = field.findChildByType(PRISMA_TYPES) ?: return null
    return maxOf(attributeColumn - maxOf(typeColumn, nameWidth + 1) - formattedWidth(type), 1)
  }

  companion object {
    /**
     * Returns `null` when no field of [block] counts.
     */
    fun of(block: ASTNode, context: PrismaFormatBlockContext): PrismaContractFieldColumns? {
      val rows = block.getChildren(FIELDS).filter { context.countCommentsIn(block, it.textRange) == 0 }
      if (rows.isEmpty()) return null
      val typeColumn = rows.maxOf { it.findChildByType(IDENTIFIER)?.textLength ?: 0 } + 1
      val typeWidth = rows.maxOf { row -> row.findChildByType(PRISMA_TYPES)?.let(::formattedWidth) ?: 0 }
      return PrismaContractFieldColumns(typeColumn, typeColumn + typeWidth + 1)
    }
  }
}

private val FIELDS = TokenSet.create(FIELD_DECLARATION)

/**
 * The width of [type] after the formatting: its tokens with the spaces of [hasSpaceBetween].
 */
private fun formattedWidth(type: ASTNode): Int {
  var width = 0
  var previous: IElementType? = null

  fun addTokens(parent: ASTNode) {
    for (child in parent.getChildren(null)) {
      val token = child.elementType
      when {
        token == WHITE_SPACE || token in PRISMA_COMMENTS -> {}
        child.firstChildNode != null -> addTokens(child)
        child.textLength > 0 -> {
          val before = previous
          val isQualifiedName = before == COLON && parent.elementType == TYPE_REFERENCE
          if (before != null && !isQualifiedName && hasSpaceBetween(before, token)) width++
          width += child.textLength
          previous = token
        }
      }
    }
  }

  addTokens(type)
  return width
}

/**
 * `spaceBetween` of emit.ts for the tokens of a type. [PrismaSpacingProcessor] has the same rules for the blocks.
 */
private fun hasSpaceBetween(previous: IElementType, token: IElementType): Boolean = when {
  // Only a tagged literal has a string after an identifier
  previous == IDENTIFIER && token == STRING_LITERAL -> false
  token == LBRACKET -> previous == COLON || previous == COMMA || previous == EQ
  token == RBRACE -> previous != LBRACE
  else -> token !in TOKENS_WITHOUT_SPACE_BEFORE && previous !in TOKENS_WITHOUT_SPACE_AFTER
}

private val TOKENS_WITHOUT_SPACE_BEFORE = TokenSet.create(LPAREN, RPAREN, RBRACKET, COMMA, QUEST, DOT, COLON)
private val TOKENS_WITHOUT_SPACE_AFTER = TokenSet.create(LPAREN, LBRACKET, DOT, AT, PLUS)
