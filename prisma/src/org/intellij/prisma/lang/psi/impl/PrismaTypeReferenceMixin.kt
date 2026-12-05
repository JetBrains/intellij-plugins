package org.intellij.prisma.lang.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.elementType
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.intellij.prisma.lang.psi.PrismaReferenceElement
import org.intellij.prisma.lang.psi.PrismaTypeReference
import org.intellij.prisma.lang.psi.spaceQualifier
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
      if (children.any { it is PsiErrorElement && it.firstChild.elementType in QUALIFIED_NAME_SEPARATORS }) return null
      return node.getChildren(NAME_SEGMENTS).lastOrNull()?.psi
    }

  override fun createReference(): PrismaReference? {
    // Another contract declares a type with a contract space, so the schema has no declaration for the reference
    if (spaceQualifier != null) return null
    return PrismaTypeNameReference.create(this)
  }
}

private val QUALIFIED_NAME_SEPARATORS = TokenSet.create(PrismaElementTypes.COLON, PrismaElementTypes.DOT)
private val NAME_SEGMENTS = TokenSet.create(PrismaElementTypes.IDENTIFIER)
