package org.intellij.prisma.ide.structureview

import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewModelBase
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiFile
import org.intellij.prisma.lang.psi.PrismaCapabilitiesDeclaration
import org.intellij.prisma.lang.psi.PrismaCapabilityKey
import org.intellij.prisma.lang.psi.PrismaDeclaration
import org.intellij.prisma.lang.psi.PrismaMemberDeclaration
import org.intellij.prisma.lang.psi.PrismaMixinDeclaration
import org.intellij.prisma.lang.psi.PrismaNamespaceDeclaration
import org.intellij.prisma.lang.psi.PrismaTypesDeclaration


class PrismaStructureViewModel(psiFile: PsiFile, editor: Editor?) :
  StructureViewModelBase(psiFile, editor, PrismaStructureViewElement(psiFile)),
  StructureViewModel.ElementInfoProvider {

  override fun isAlwaysShowsPlus(element: StructureViewTreeElement): Boolean = false

  override fun isAlwaysLeaf(element: StructureViewTreeElement): Boolean = false

  override fun getSorters(): Array<Sorter> {
    return arrayOf(Sorter.ALPHA_SORTER)
  }

  override fun getSuitableClasses(): Array<Class<*>> {
    return arrayOf(
      PrismaDeclaration::class.java, PrismaMemberDeclaration::class.java,
      PrismaNamespaceDeclaration::class.java, PrismaTypesDeclaration::class.java, PrismaMixinDeclaration::class.java,
      PrismaCapabilitiesDeclaration::class.java, PrismaCapabilityKey::class.java,
    )
  }
}