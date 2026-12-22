package org.intellij.prisma.ide.formatter

import com.intellij.formatting.Indent
import com.intellij.lang.ASTNode
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType.WHITE_SPACE
import com.intellij.psi.impl.source.tree.TreeUtil
import com.intellij.psi.tree.TokenSet
import org.intellij.prisma.lang.psi.DOC_COMMENT
import org.intellij.prisma.lang.psi.DOC_COMMENT_END
import org.intellij.prisma.lang.psi.DOC_COMMENT_LEADING_ASTERISK
import org.intellij.prisma.lang.psi.PRISMA_BLOCKS
import org.intellij.prisma.lang.psi.PRISMA_BRACES
import org.intellij.prisma.lang.psi.PRISMA_COMMENTS
import org.intellij.prisma.lang.psi.PrismaCapabilitiesBlock
import org.intellij.prisma.lang.psi.PrismaElementTypes.ARGUMENTS_LIST
import org.intellij.prisma.lang.psi.PrismaElementTypes.ARRAY_EXPRESSION
import org.intellij.prisma.lang.psi.PrismaElementTypes.BLOCK_ATTRIBUTE
import org.intellij.prisma.lang.psi.PrismaElementTypes.ENUM_VALUE_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.FIELD_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.KEY_VALUE
import org.intellij.prisma.lang.psi.PrismaElementTypes.OBJECT_LITERAL_EXPRESSION
import org.intellij.prisma.lang.psi.PrismaElementTypes.TYPE_ALIAS
import org.intellij.prisma.lang.psi.PrismaEnumDeclarationBlock
import org.intellij.prisma.lang.psi.PrismaFieldDeclarationBlock
import org.intellij.prisma.lang.psi.PrismaKeyValueBlock
import org.intellij.prisma.lang.psi.PrismaNamespaceBlock
import org.intellij.prisma.lang.psi.PrismaTypesBlock


class PrismaIndentProcessor(private val context: PrismaFormatBlockContext) {
  fun getIndent(node: ASTNode): Indent {
    val elementType = node.elementType
    val parent: ASTNode? = node.treeParent

    if (parent == null || parent.treeParent == null) {
      return Indent.getNoneIndent()
    }

    if (elementType == DOC_COMMENT_LEADING_ASTERISK || elementType == DOC_COMMENT_END) {
      return Indent.getSpaceIndent(1, true)
    }

    val parentType = parent.elementType
    if (parentType in PRISMA_BLOCKS) {
      if (elementType in PRISMA_BRACES) {
        return Indent.getNoneIndent()
      }
      if (elementType in PRISMA_COMMENTS) {
        val prev: ASTNode? = node.treePrev
        // trailing comments
        if (prev?.elementType != WHITE_SPACE || prev?.textContains('\n') != true) {
          return Indent.getNoneIndent()
        }
      }

      return Indent.getNormalIndent()
    }

    // A contract member that a comment breaks continues one indent deeper on the next line,
    // and each later comment in the member adds one more indent (psl-parser/src/format/emit.ts)
    if (context.dialect.formatsAsPrisma8 && node.treePrev != null) {
      contractContinuationIndent(node)?.let { return it }
    }
    if (context.dialect.formatsAsPrisma8 && parentType in CONTRACT_MEMBERS && node.treePrev != null) {
      return Indent.getNormalIndent()
    }

    return Indent.getNoneIndent()
  }

  /**
   * The indent of [node] in a contract member, relative to the closest ancestor that starts a line:
   * one indent for each comment between the start of that ancestor and [node].
   * Returns `null` when no comment comes before [node] in the member.
   */
  private fun contractContinuationIndent(node: ASTNode): Indent? {
    val member = generateSequence(node) { it.treeParent }.firstOrNull { it.treeParent?.elementType in PRISMA_BLOCKS } ?: return null
    if (member == node) return null
    val block = member.treeParent
    val nodeOffset = node.startOffset
    if (context.countCommentsIn(block, TextRange(member.startOffset, nodeOffset)) == 0) return null
    // A line break inside a contract member comes only after a comment
    val lineStart = generateSequence(node.treeParent) { it.treeParent }
                      .takeWhile { it != member }
                      .firstOrNull { isAfterComment(it) } ?: member
    val comments = context.countCommentsIn(block, TextRange(lineStart.startOffset, nodeOffset))
    return if (comments > 0) Indent.getSpaceIndent(comments * context.indentSize) else null
  }

  /**
   * `true` when a comment is the last token before [node]. A doc comment has tokens of its own, so its node is the parent of the leaf.
   */
  private fun isAfterComment(node: ASTNode): Boolean {
    val leaf = generateSequence(TreeUtil.prevLeaf(node)) { TreeUtil.prevLeaf(it) }.firstOrNull { it.elementType != WHITE_SPACE }
    return leaf != null && (leaf.elementType in PRISMA_COMMENTS || leaf.treeParent?.elementType == DOC_COMMENT)
  }

  fun getChildIndent(node: ASTNode): Indent? {
    if (node.elementType == DOC_COMMENT) {
      return Indent.getSpaceIndent(1)
    }

    return when (node.psi) {
      is PsiFile -> Indent.getNoneIndent()
      is PrismaFieldDeclarationBlock, is PrismaKeyValueBlock, is PrismaEnumDeclarationBlock,
      is PrismaNamespaceBlock, is PrismaTypesBlock, is PrismaCapabilitiesBlock -> Indent.getNormalIndent()
      else -> Indent.getNoneIndent()
    }
  }
}

private val CONTRACT_MEMBERS = TokenSet.create(
  FIELD_DECLARATION, KEY_VALUE, ENUM_VALUE_DECLARATION, TYPE_ALIAS, BLOCK_ATTRIBUTE,
  ARGUMENTS_LIST, ARRAY_EXPRESSION, OBJECT_LITERAL_EXPRESSION,
)
