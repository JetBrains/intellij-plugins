package org.intellij.prisma.lang.resolve

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.ResolveState
import com.intellij.psi.util.parentOfType
import org.intellij.prisma.lang.PrismaConstants.PrimitiveTypes
import org.intellij.prisma.lang.psi.PrismaEntityDeclaration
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
   * A bare name of a primitive type does not see them: without a declaration in the first two scopes, it is the scalar type.
   *
   * A resolve asks only for the declarations of its name.
   * A declaration of the first scope goes to the processor at once, so a resolve that ends there reads no other file.
   */
  override fun processCandidates(processor: PrismaProcessor, state: ResolveState, element: PsiElement) {
    val name = (processor as? PrismaResolveProcessor)?.name
    val qualifier = (element as? PrismaTypeReference)?.namespaceQualifierName
    val namespace = element.parentOfType<PrismaNamespaceDeclaration>()?.name
    val isPrimitiveTypeName = name in PrimitiveTypes.ALL

    val laterScopes = mutableListOf<Pair<Int, PrismaEntityDeclaration>>()
    for (declaration in findEntityDeclarations(element, name)) {
      val scope = scopeOrder(declaration.namespaceName, qualifier, namespace) ?: continue
      if (scope == OTHER_NAMESPACES_SCOPE && isPrimitiveTypeName) continue
      if (scope > 0) {
        laterScopes.add(scope to declaration)
      }
      else if (!processor.execute(declaration, state)) {
        return
      }
    }

    laterScopes.sortBy { it.first }
    for ((_, declaration) in laterScopes) {
      if (!processor.execute(declaration, state)) return
    }
  }

  /**
   * The order of the scope of a declaration in [declarationNamespace] for a name with [qualifier] in [namespace].
   * The first scope is 0. Returns `null` when the name does not see the declaration.
   */
  private fun scopeOrder(declarationNamespace: String?, qualifier: String?, namespace: String?): Int? = when {
    qualifier != null -> if (declarationNamespace == qualifier) 0 else null
    declarationNamespace == namespace -> 0
    declarationNamespace == null -> 1
    else -> OTHER_NAMESPACES_SCOPE
  }

  companion object {
    fun create(element: PrismaReferenceElement): PrismaTypeNameReference? {
      val identifier = element.referenceNameElement ?: return null
      val range = TextRange.from(identifier.startOffsetInParent, identifier.textLength)
      return PrismaTypeNameReference(element, range)
    }
  }
}

private const val OTHER_NAMESPACES_SCOPE = 2
