package org.intellij.prisma.lang.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.intellij.prisma.ide.lsp.Prisma8ServerFeature
import org.intellij.prisma.ide.lsp.isServedByPrisma8Server
import org.intellij.prisma.lang.psi.PrismaReferenceElement
import org.intellij.prisma.lang.resolve.PrismaReference

abstract class PrismaReferenceElementBase(node: ASTNode) : PrismaElementImpl(node), PrismaReferenceElement {

  /**
   * The platform reads this reference for go to definition, find usages, and rename.
   * While the Prisma 8 language server supplies them for the file, the element has no reference, so that no result shows twice.
   */
  final override fun getReference(): PrismaReference? {
    if (containingFile.isServedByPrisma8Server(Prisma8ServerFeature.NAVIGATION)) return null
    return nativeReference
  }

  private val nativeReference: PrismaReference?
    get() = CachedValuesManager.getCachedValue(this) {
      CachedValueProvider.Result.create(createReference(), this)
    }

  protected abstract fun createReference(): PrismaReference?

  /**
   * Resolves with the native resolve, also while a language server runs. The native features that stay on need it.
   */
  override fun resolve(): PsiElement? = nativeReference?.resolve()
}