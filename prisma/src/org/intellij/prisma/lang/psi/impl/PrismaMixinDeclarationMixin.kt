// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.navigation.ItemPresentation
import com.intellij.psi.PsiElement
import com.intellij.psi.util.startOffset
import javax.swing.Icon
import org.intellij.prisma.lang.presentation.getPresentation
import org.intellij.prisma.lang.presentation.icon
import org.intellij.prisma.lang.prismaDialect
import org.intellij.prisma.lang.psi.PrismaBlock
import org.intellij.prisma.lang.psi.PrismaElementFactory
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.intellij.prisma.lang.psi.PrismaMixinDeclaration

abstract class PrismaMixinDeclarationMixin(node: ASTNode) : PrismaElementImpl(node), PrismaMixinDeclaration {
  override fun getName(): String? = nameIdentifier?.text

  override fun setName(name: String): PsiElement {
    nameIdentifier?.replace(PrismaElementFactory.createIdentifier(project, name, containingFile.prismaDialect))
    return this
  }

  override fun getNameIdentifier(): PsiElement? = findChildByType(PrismaElementTypes.IDENTIFIER)

  override fun getBlock(): PrismaBlock? = findChildByClass(PrismaBlock::class.java)

  override fun getTextOffset(): Int = nameIdentifier?.startOffset ?: super.getTextOffset()

  override fun getPresentation(): ItemPresentation = getPresentation(this)

  override fun getIcon(flags: Int): Icon? = icon
}
