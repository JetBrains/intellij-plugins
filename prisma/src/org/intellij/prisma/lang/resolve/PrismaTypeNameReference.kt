package org.intellij.prisma.lang.resolve

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.ResolveState
import com.intellij.psi.util.parentOfType
import org.intellij.prisma.lang.psi.PrismaDeclaration
import org.intellij.prisma.lang.psi.PrismaNamespaceDeclaration
import org.intellij.prisma.lang.psi.PrismaReferenceElement
import org.intellij.prisma.lang.psi.PrismaTypeReference

class PrismaTypeNameReference(
  element: PsiElement,
  range: TextRange,
  soft: Boolean = false,
) : PrismaReference(element, range, soft) {

  /**
   * Follows the scopes of the Prisma 8 binder.
   * A name with a namespace sees only the declarations of that namespace.
   * A name without one sees the namespace of the reference first, and then the top level of the schema.
   * The other namespaces come last, because the default namespace of the target can be one of them.
   */
  override fun processCandidates(processor: PrismaProcessor, state: ResolveState, element: PsiElement) {
    val qualifier = (element as? PrismaTypeReference)?.namespaceQualifierName
    if (qualifier != null) {
      processNamespaces(processor, state, element) { it == qualifier }
      return
    }

    val namespace = element.parentOfType<PrismaNamespaceDeclaration>()?.name
    if (namespace != null && !processNamespaces(processor, state, element) { it == namespace }) return
    if (!processNamespaces(processor, state, element) { it == null }) return
    processNamespaces(processor, state, element) { it != null && it != namespace }
  }

  private fun processNamespaces(
    processor: PrismaProcessor,
    state: ResolveState,
    element: PsiElement,
    accepts: (namespace: String?) -> Boolean,
  ): Boolean {
    processor.filter = { accepts((it as? PrismaDeclaration)?.namespaceName) }
    return processEntityDeclarations(processor, state, element)
  }

  companion object {
    fun create(element: PrismaReferenceElement): PrismaTypeNameReference? {
      val identifier = element.referenceNameElement ?: return null
      val range = TextRange.from(identifier.startOffsetInParent, identifier.textLength)
      return PrismaTypeNameReference(element, range)
    }
  }
}
