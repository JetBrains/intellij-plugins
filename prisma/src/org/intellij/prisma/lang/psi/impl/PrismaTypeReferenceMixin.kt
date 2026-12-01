package org.intellij.prisma.lang.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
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

  override val referenceNameElement: PsiElement?
    get() {
      // A qualified contract type, such as `auth.User` or `supabase:auth.User`, is resolved by the server
      if (node.findChildByType(QUALIFIED_NAME_SEPARATORS) != null) return null
      return identifier ?: unsupportedType?.identifier
    }

  override fun createReference(): PrismaReference? {
    return PrismaTypeNameReference.create(this)
  }
}

private val QUALIFIED_NAME_SEPARATORS = TokenSet.create(PrismaElementTypes.COLON, PrismaElementTypes.DOT)
