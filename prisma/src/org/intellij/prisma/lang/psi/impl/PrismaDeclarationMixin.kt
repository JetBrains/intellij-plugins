package org.intellij.prisma.lang.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
import com.intellij.psi.ResolveState
import com.intellij.psi.scope.PsiScopeProcessor
import com.intellij.psi.stubs.IStubElementType
import com.intellij.psi.util.parentOfType
import org.intellij.prisma.lang.psi.PrismaBlock
import org.intellij.prisma.lang.psi.PrismaDeclaration
import org.intellij.prisma.lang.psi.PrismaMemberDeclaration
import org.intellij.prisma.lang.psi.PrismaNamespaceDeclaration
import org.intellij.prisma.lang.psi.stubs.PrismaDeclarationStub
import org.intellij.prisma.lang.resolve.PrismaResolveProcessor

abstract class PrismaDeclarationMixin<S : PrismaDeclarationStub<*>> : PrismaNamedElementImpl<S>, PrismaDeclaration {
  constructor(node: ASTNode) : super(node)

  constructor(stub: S, nodeType: IStubElementType<*, *>) : super(stub, nodeType)

  override val namespaceName: String?
    get() {
      val stub = greenStub
      if (stub != null) return stub.namespaceName
      return parentOfType<PrismaNamespaceDeclaration>()?.name
    }

  override fun getBlock(): PrismaBlock? = findChildByClass(PrismaBlock::class.java)

  override fun getMembers(): List<PrismaMemberDeclaration> =
    getBlock()?.getMembers()?.filterIsInstance<PrismaMemberDeclaration>() ?: emptyList()

  override fun findMemberByName(name: String): PrismaMemberDeclaration? =
    getBlock()?.findMemberByName(name) as? PrismaMemberDeclaration

  /**
   * Gives the members to [processor]. A resolve gets only the first member with its name.
   */
  override fun processDeclarations(
    processor: PsiScopeProcessor,
    state: ResolveState,
    lastParent: PsiElement?,
    place: PsiElement,
  ): Boolean {
    if (processor is PrismaResolveProcessor) {
      val member = findMemberByName(processor.name)
      if (member != null && !processor.execute(member, state)) {
        return false
      }
    }
    else {
      for (member in getMembers()) {
        if (!processor.execute(member, state)) {
          return false
        }
      }
    }

    return super.processDeclarations(processor, state, lastParent, place)
  }
}