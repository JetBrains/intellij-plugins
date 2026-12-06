package org.intellij.prisma.lang.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.psi.stubs.IStubElementType
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiTreeUtil
import org.intellij.prisma.lang.psi.PrismaFieldDeclaration
import org.intellij.prisma.lang.psi.PrismaMemberDeclaration
import org.intellij.prisma.lang.psi.PrismaTypeSignature
import org.intellij.prisma.lang.psi.stubs.PrismaFieldDeclarationStub
import org.intellij.prisma.lang.types.PrismaAnyType
import org.intellij.prisma.lang.types.PrismaType
import org.intellij.prisma.lang.types.createCachedTypeResult

abstract class PrismaFieldDeclarationMixin :
  PrismaNamedElementImpl<PrismaFieldDeclarationStub>,
  PrismaMemberDeclaration,
  PrismaFieldDeclaration {

  constructor(node: ASTNode) : super(node)

  constructor(stub: PrismaFieldDeclarationStub, nodeType: IStubElementType<*, *>) : super(stub, nodeType)

  override val type: PrismaType
    get() = CachedValuesManager.getCachedValue(this) {
      val typeSignature = PsiTreeUtil.getChildOfType(this, PrismaTypeSignature::class.java)
      val calculatedType = typeSignature?.type ?: PrismaAnyType
      createCachedTypeResult(calculatedType, this)
    }

  override fun getNativeType(): String? = CachedValuesManager.getCachedValue(this) {
    val nativeType = fieldAttributeList
      .asSequence()
      .mapNotNull { it.pathExpression }
      .find { it.qualifier?.textMatches("db") ?: false }
      ?.referenceName
    CachedValueProvider.Result.create(nativeType, containingFile)
  }
}