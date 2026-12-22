package org.intellij.prisma.ide.formatter

import com.intellij.lang.ASTNode
import com.intellij.openapi.util.TextRange
import com.intellij.psi.codeStyle.CodeStyleSettings
import org.intellij.prisma.ide.formatter.settings.PrismaCodeStyleSettings
import org.intellij.prisma.lang.PrismaDialect
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.PrismaLanguage
import org.intellij.prisma.lang.psi.PRISMA_BLOCKS
import org.intellij.prisma.lang.psi.PRISMA_COMMENTS

/**
 * The state that all blocks of one formatting model share.
 * [dialect] is the dialect of the formatted file. A Prisma 8 contract follows the rules of the Prisma 8 formatter.
 */
class PrismaFormatBlockContext(settings: CodeStyleSettings, val dialect: PrismaDialect) {
  val commonSettings = settings.getCommonSettings(PrismaLanguage)
  val customSettings = settings.getCustomSettings(PrismaCodeStyleSettings::class.java)
  val indentSize: Int = settings.getIndentSize(PrismaFileType)

  private val commentOffsets = HashMap<ASTNode, IntArray>()
  private val contractFieldColumns = HashMap<ASTNode, PrismaContractFieldColumns?>()

  /**
   * The columns of the fields of [block], a block of a contract, or `null` when no field of the block sets a column.
   */
  fun contractFieldColumnsOf(block: ASTNode): PrismaContractFieldColumns? =
    contractFieldColumns.getOrPut(block) { PrismaContractFieldColumns.of(block, this) }

  /**
   * The number of comments that start in [range], a range of the file in a member of [block].
   * A comment at any depth of the member counts. One scan of [block] gives the answer for all its members.
   */
  fun countCommentsIn(block: ASTNode, range: TextRange): Int {
    val offsets = commentOffsets.getOrPut(block) {
      val result = mutableListOf<Int>()
      collectCommentOffsets(block, block.startOffset, result)
      result.toIntArray()
    }
    if (offsets.isEmpty()) return 0
    return countBefore(offsets, range.endOffset) - countBefore(offsets, range.startOffset)
  }
}

/**
 * Adds the start offsets of the comments in [parent], in the order of the file. A nested block keeps its own comments.
 */
private fun collectCommentOffsets(parent: ASTNode, parentOffset: Int, offsets: MutableList<Int>) {
  var offset = parentOffset
  var child = parent.firstChildNode
  while (child != null) {
    val type = child.elementType
    if (type in PRISMA_COMMENTS) {
      offsets.add(offset)
    }
    else if (type !in PRISMA_BLOCKS) {
      collectCommentOffsets(child, offset, offsets)
    }
    offset += child.textLength
    child = child.treeNext
  }
}

/**
 * The number of [offsets] before [offset]. The offsets are in ascending order.
 */
private fun countBefore(offsets: IntArray, offset: Int): Int {
  val index = offsets.binarySearch(offset)
  return if (index >= 0) index else -index - 1
}