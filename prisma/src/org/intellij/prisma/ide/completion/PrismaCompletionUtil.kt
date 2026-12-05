package org.intellij.prisma.ide.completion

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.elementType
import com.intellij.psi.util.parentOfType
import com.intellij.util.ProcessingContext
import org.intellij.prisma.ide.schema.PrismaSchemaPath
import org.intellij.prisma.lang.psi.PrismaBlockAttribute
import org.intellij.prisma.lang.psi.PrismaBlockOwner
import org.intellij.prisma.lang.psi.PrismaDeclaration
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.intellij.prisma.lang.psi.PrismaEntityDeclaration
import org.intellij.prisma.lang.psi.PrismaFieldAttribute
import org.intellij.prisma.lang.psi.PrismaFieldAttributeOwner
import org.intellij.prisma.lang.psi.findAttributeOwnerBefore
import org.intellij.prisma.lang.psi.skipWhitespacesBackwardWithoutNewLines

fun findAttributeOwner(position: PsiElement?): PrismaFieldAttributeOwner? {
  val owner: PrismaFieldAttributeOwner? = when {
    position is PsiWhiteSpace -> position.skipWhitespacesBackwardWithoutNewLines()?.parentOfType(true)
    position.elementType == PrismaElementTypes.IDENTIFIER -> position?.parentOfType()
    else -> null
  }
  return owner?.let { findAttributeOwnerBefore(it) } ?: owner
}

/**
 * The attribute names in [declaration], a declaration or a contract mixin.
 * An attribute is a child of the declaration, of its block, or of a member of the block.
 */
fun collectExistingAttributeNames(declaration: PrismaBlockOwner): Set<String> {
  val names = mutableSetOf<String>()
  addAttributeNames(declaration, names)
  for (member in declaration.getBlock()?.children.orEmpty()) {
    if (member is PrismaBlockAttribute) {
      PrismaSchemaPath.getSchemaLabel(member)?.let { names.add(it) }
    }
    else {
      addAttributeNames(member, names)
    }
  }
  return names
}

private fun addAttributeNames(parent: PsiElement, names: MutableSet<String>) {
  for (child in parent.children) {
    if (child is PrismaBlockAttribute || child is PrismaFieldAttribute) {
      PrismaSchemaPath.getSchemaLabel(child)?.let { names.add(it) }
    }
  }
}

fun collectExistingAttributeNames(attributeOwner: PrismaFieldAttributeOwner): Set<String> {
  return attributeOwner.fieldAttributeList.mapNotNullTo(mutableSetOf()) { PrismaSchemaPath.getSchemaLabel(it) }
}

fun collectExistingMemberNames(parameters: CompletionParameters) =
  parameters.originalPosition?.parentOfType<PrismaDeclaration>()?.let {
    collectExistingMemberNames(it)
  } ?: emptySet()

fun collectExistingMemberNames(declaration: PrismaDeclaration): Set<String> {
  return declaration.getMembers().mapNotNull { PrismaSchemaPath.getSchemaLabel(it) }.toSet()
}

val PRISMA_ENTITY_DECLARATION = Key.create<PrismaEntityDeclaration>("prisma.containing.declaration")

internal fun ProcessingContext?.populateContext(entityDeclaration: PrismaEntityDeclaration?) {
  if (this == null) return

  entityDeclaration?.let { put(PRISMA_ENTITY_DECLARATION, it) }
}