package org.intellij.prisma.lang.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
import com.intellij.psi.TokenType
import com.intellij.psi.tree.TokenSet
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.intellij.prisma.lang.psi.PrismaReferenceElement
import org.intellij.prisma.lang.psi.PrismaTypeReference
import org.intellij.prisma.lang.resolve.PrismaReference
import org.intellij.prisma.lang.resolve.PrismaTypeNameReference

abstract class PrismaTypeReferenceMixin(node: ASTNode) :
  PrismaReferenceElementBase(node),
  PrismaTypeReference,
  PrismaReferenceElement {

  /**
   * The last segment of a qualified name: `User` in `auth.User` and in `supabase:auth.User`.
   * As in the Prisma 8 binder, a name with a missing segment or with too many segments names nothing.
   */
  override val referenceNameElement: PsiElement?
    get() {
      unsupportedType?.let { return it.identifier }
      return readQualifiedName().name?.psi
    }

  /**
   * The namespace of a qualified type: `auth` in `auth.User` and in `supabase:auth.User`.
   */
  override fun getNamespaceQualifierName(): String? = readQualifiedName().namespace?.text

  /**
   * The contract space of a qualified type: `supabase` in `supabase:auth.User`.
   * Another contract declares such a type.
   */
  override fun getSpaceQualifierName(): String? = readQualifiedName().space?.text

  /**
   * Reads the segments of the name in one pass over the children.
   * A qualifier is the identifier before the first separator of its kind, on the line of the separator.
   * The parser puts a segment with an error in an error element, so only correct segments are children.
   */
  private fun readQualifiedName(): QualifiedName {
    var space: ASTNode? = null
    var namespace: ASTNode? = null
    var name: ASTNode? = null
    var hasColon = false
    var hasDot = false
    var hasSegmentError = false
    var previous: ASTNode? = null

    var child = node.firstChildNode
    while (child != null) {
      val type = child.elementType
      when (type) {
        PrismaElementTypes.IDENTIFIER -> name = child
        PrismaElementTypes.COLON -> if (!hasColon) {
          hasColon = true
          space = previous?.takeIf { it.elementType == PrismaElementTypes.IDENTIFIER }
        }
        PrismaElementTypes.DOT -> if (!hasDot) {
          hasDot = true
          namespace = previous?.takeIf { it.elementType == PrismaElementTypes.IDENTIFIER }
        }
        TokenType.ERROR_ELEMENT -> if (child.firstChildNode?.elementType in QUALIFIED_NAME_SEPARATORS) hasSegmentError = true
      }
      if (type != TokenType.WHITE_SPACE || child.textContains('\n')) previous = child
      child = child.treeNext
    }
    return QualifiedName(space, namespace, name.takeUnless { hasSegmentError })
  }

  override fun createReference(): PrismaReference? {
    // Another contract declares a type with a contract space, so the schema has no declaration for the reference
    if (spaceQualifierName != null) return null
    return PrismaTypeNameReference.create(this)
  }
}

private class QualifiedName(val space: ASTNode?, val namespace: ASTNode?, val name: ASTNode?)

private val QUALIFIED_NAME_SEPARATORS = TokenSet.create(PrismaElementTypes.COLON, PrismaElementTypes.DOT)
