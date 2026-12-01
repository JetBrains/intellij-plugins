// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.highlighting

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiElement
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.elementType
import org.intellij.prisma.PRISMA_BUNDLE
import org.intellij.prisma.PrismaBundle
import org.intellij.prisma.lang.prismaDialect
import org.intellij.prisma.lang.psi.PrismaBlock
import org.intellij.prisma.lang.psi.PrismaBlockAttribute
import org.intellij.prisma.lang.psi.PrismaElementTypes.BLOCK_KEYWORD
import org.intellij.prisma.lang.psi.PrismaElementTypes.COLON
import org.intellij.prisma.lang.psi.PrismaElementTypes.DOT
import org.intellij.prisma.lang.psi.PrismaElementTypes.ENUM
import org.intellij.prisma.lang.psi.PrismaElementTypes.EQ
import org.intellij.prisma.lang.psi.PrismaElementTypes.MIXIN
import org.intellij.prisma.lang.psi.PrismaElementTypes.NAMESPACE
import org.intellij.prisma.lang.psi.PrismaElementTypes.PLUS
import org.intellij.prisma.lang.psi.PrismaElementTypes.TYPES
import org.intellij.prisma.lang.psi.PrismaEnumDeclaration
import org.intellij.prisma.lang.psi.PrismaEnumValueDeclaration
import org.intellij.prisma.lang.psi.PrismaGenericBlockDeclaration
import org.intellij.prisma.lang.psi.PrismaKeyValue
import org.intellij.prisma.lang.psi.PrismaKeyValueBlock
import org.intellij.prisma.lang.psi.PrismaMemberDeclaration
import org.intellij.prisma.lang.psi.PrismaMixinDeclaration
import org.intellij.prisma.lang.psi.PrismaMixinInclusion
import org.intellij.prisma.lang.psi.PrismaNamespaceDeclaration
import org.intellij.prisma.lang.psi.PrismaNullableElementListType
import org.intellij.prisma.lang.psi.PrismaNullableElementOptionalListType
import org.intellij.prisma.lang.psi.PrismaObjectLiteralExpression
import org.intellij.prisma.lang.psi.PrismaTaggedLiteralExpression
import org.intellij.prisma.lang.psi.PrismaTypeReference
import org.intellij.prisma.lang.psi.PrismaTypesDeclaration
import org.intellij.prisma.lang.psi.skipWhitespacesBackwardWithoutNewLines
import org.jetbrains.annotations.PropertyKey

/**
 * Reports each Prisma 8 construct in a file whose dialect has no [org.intellij.prisma.lang.PrismaDialect.hasPrisma8Syntax].
 * The parser accepts two more forms in both dialects, and the Prisma 7 parser rejects them:
 * an enum without a name, and a member on the line of the member before it. Each has its own message.
 */
class PrismaDialectAnnotator : Annotator {
  override fun annotate(element: PsiElement, holder: AnnotationHolder) {
    @PropertyKey(resourceBundle = PRISMA_BUNDLE) val messageKey = when {
      isPrisma8Syntax(element) -> "prisma.dialect.prisma8.syntax"
      isKeywordOfEnumWithoutName(element) -> "prisma.dialect.enum.name.expected"
      isMemberOnLineOfMember(element) -> "prisma.dialect.member.own.line"
      else -> return
    }
    if (element.containingFile.prismaDialect.hasPrisma8Syntax) return
    holder.newAnnotation(HighlightSeverity.ERROR, PrismaBundle.message(messageKey))
      .range(element)
      .create()
  }

  private fun isPrisma8Syntax(element: PsiElement): Boolean {
    val parent = element.parent
    return when (element.elementType) {
      BLOCK_KEYWORD -> parent is PrismaGenericBlockDeclaration
      NAMESPACE -> parent is PrismaNamespaceDeclaration
      TYPES -> parent is PrismaTypesDeclaration
      MIXIN -> parent is PrismaMixinDeclaration
      PLUS -> parent is PrismaMixinInclusion
      EQ -> parent is PrismaEnumValueDeclaration
      else -> when (element) {
        is PrismaTypeReference -> element.argumentsList != null || element.node.findChildByType(QUALIFIED_NAME_SEPARATORS) != null
        is PrismaNullableElementListType, is PrismaNullableElementOptionalListType -> true
        is PrismaTaggedLiteralExpression, is PrismaObjectLiteralExpression -> true
        is PrismaKeyValue -> parent is PrismaKeyValueBlock && element.node.findChildByType(EQ) == null
        else -> false
      }
    }
  }

  /**
   * An enum without `{` already has a parser error, so only an enum with a block counts.
   */
  private fun isKeywordOfEnumWithoutName(element: PsiElement): Boolean {
    if (element.elementType != ENUM) return false
    val enum = element.parent as? PrismaEnumDeclaration ?: return false
    return enum.identifier == null && enum.enumDeclarationBlock != null
  }

  /**
   * A member with a parser error already has an error, for example the name after a field in `t DateTime upd`.
   */
  private fun isMemberOnLineOfMember(element: PsiElement): Boolean {
    if (!isMember(element) || element.parent !is PrismaBlock) return false
    return isMember(element.skipWhitespacesBackwardWithoutNewLines()) && !PsiTreeUtil.hasErrorElements(element)
  }

  private fun isMember(element: PsiElement?): Boolean = element is PrismaMemberDeclaration || element is PrismaBlockAttribute
}

private val QUALIFIED_NAME_SEPARATORS = TokenSet.create(COLON, DOT)
