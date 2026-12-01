package org.intellij.prisma.ide.structureview

import com.intellij.ide.projectView.PresentationData
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.SortableTreeElement
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.navigation.ItemPresentation
import com.intellij.psi.NavigatablePsiElement
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.childrenOfType
import org.intellij.prisma.PrismaIcons
import org.intellij.prisma.lang.PrismaConstants.Keywords
import org.intellij.prisma.lang.psi.PrismaBlock
import org.intellij.prisma.lang.psi.PrismaDeclaration
import org.intellij.prisma.lang.psi.PrismaFile
import org.intellij.prisma.lang.psi.PrismaMemberDeclaration
import org.intellij.prisma.lang.psi.PrismaMixinDeclaration
import org.intellij.prisma.lang.psi.PrismaNamespaceDeclaration
import org.intellij.prisma.lang.psi.PrismaTypeAlias
import org.intellij.prisma.lang.psi.PrismaTypesDeclaration

class PrismaStructureViewElement(val element: NavigatablePsiElement) : StructureViewTreeElement, SortableTreeElement {
  override fun getPresentation(): ItemPresentation = when (element) {
    is PrismaTypesDeclaration -> PresentationData(Keywords.TYPES, null, PrismaIcons.ALIAS, null)
    else -> element.presentation ?: PresentationData()
  }

  override fun navigate(requestFocus: Boolean) = element.navigate(requestFocus)

  override fun canNavigate(): Boolean = element.canNavigate()

  override fun canNavigateToSource(): Boolean = element.canNavigateToSource()

  override fun getValue(): Any = element

  override fun getAlphaSortKey(): String = element.name.orEmpty()

  override fun getChildren(): Array<TreeElement> {
    return when (element) {
      is PrismaFile -> structureDeclarations(element)
      is PrismaNamespaceDeclaration -> element.namespaceBlock?.let(::structureDeclarations) ?: emptyArray()
      is PrismaTypesDeclaration -> element.typesBlock?.childrenOfType<PrismaTypeAlias>().orEmpty().map(::PrismaStructureViewElement).toTypedArray()
      is PrismaMixinDeclaration -> PsiTreeUtil.getChildOfType(element, PrismaBlock::class.java)?.getMembers().orEmpty()
        .filterIsInstance<PrismaMemberDeclaration>().map(::PrismaStructureViewElement).toTypedArray()
      is PrismaDeclaration -> element.getMembers().map { PrismaStructureViewElement(it) }.toTypedArray()
      else -> emptyArray()
    }
  }
}

/**
 * The declarations of a file or of a contract namespace, with the namespaces, `types` blocks, and mixins of a contract.
 */
private fun structureDeclarations(parent: PsiElement): Array<TreeElement> =
  parent.children
    .filter { it is PrismaDeclaration || it is PrismaNamespaceDeclaration || it is PrismaTypesDeclaration || it is PrismaMixinDeclaration }
    .map { PrismaStructureViewElement(it as NavigatablePsiElement) }
    .toTypedArray()
