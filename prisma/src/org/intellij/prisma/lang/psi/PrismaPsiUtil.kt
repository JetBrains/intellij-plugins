package org.intellij.prisma.lang.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.elementType
import com.intellij.psi.util.parentOfType
import org.intellij.prisma.ide.schema.types.PrismaDatasourceProviderType

fun PrismaPathExpression.findTopmostPathParent(): PsiElement? {
  return PsiTreeUtil.skipParentsOfType(this, PrismaPathExpression::class.java)
}

val PrismaQualifiedReferenceElement.leftmostQualifier: PsiElement
  get() {
    var result: PsiElement = this
    while (result is PrismaQualifiedReferenceElement) {
      val child = result.qualifier
      if (child != null) {
        result = child
      }
      else {
        return result
      }
    }
    return result
  }


/**
 * The declaration kind whose members a contract mixin declares: a `model mixin` declares model members.
 * `null` for a mixin of a generic block keyword.
 */
val PrismaMixinDeclaration.memberDeclarationClass: Class<out PrismaEntityDeclaration>?
  get() = when (node.findChildByType(MIXIN_KEYWORDS)?.elementType) {
    PrismaElementTypes.MODEL -> PrismaModelDeclaration::class.java
    PrismaElementTypes.TYPE -> PrismaTypeDeclaration::class.java
    PrismaElementTypes.ENUM -> PrismaEnumDeclaration::class.java
    else -> null
  }

private val MIXIN_KEYWORDS = TokenSet.create(PrismaElementTypes.MODEL, PrismaElementTypes.TYPE, PrismaElementTypes.ENUM)

/**
 * The namespace of a qualified type: `auth` in `auth.User` and in `supabase:auth.User`.
 */
val PrismaTypeReference.namespaceQualifier: PsiElement?
  get() = qualifierBefore(PrismaElementTypes.DOT)

/**
 * The contract space of a qualified type: `supabase` in `supabase:auth.User`.
 * Another contract declares such a type.
 */
val PrismaTypeReference.spaceQualifier: PsiElement?
  get() = qualifierBefore(PrismaElementTypes.COLON)

val PrismaTypeReference.isQualified: Boolean
  get() = spaceQualifier != null || namespaceQualifier != null

private fun PrismaTypeReference.qualifierBefore(separator: IElementType): PsiElement? =
  node.findChildByType(separator)?.psi.skipWhitespacesBackwardWithoutNewLines()
    ?.takeIf { it.elementType == PrismaElementTypes.IDENTIFIER }

/**
 * The name of the namespace that holds the element, or `null` at the top level of the file.
 */
val PsiElement.namespaceName: String?
  get() = parentOfType<PrismaNamespaceDeclaration>()?.name

val PsiElement.isKeyword: Boolean
  get() = elementType in PRISMA_KEYWORDS

fun PsiElement.resolveDatasourceTypes(): Set<PrismaDatasourceProviderType> =
  (containingFile as? PrismaFile)?.metadata?.datasourceTypes ?: emptySet()

fun PsiElement?.skipWhitespacesForwardWithoutNewLines(): PsiElement? =
  PsiTreeUtil.skipMatching(this, { it.nextSibling }, { it is PsiWhiteSpace && !it.textContains('\n') })

fun PsiElement?.skipWhitespacesBackwardWithoutNewLines(): PsiElement? =
  PsiTreeUtil.skipMatching(this, { it.prevSibling }, { it is PsiWhiteSpace && !it.textContains('\n') })

/**
 * A name after a member on the same line parses as the next member, for example `upd` in `t DateTime upd`.
 * Returns the member before it, which owns the attribute that the name starts.
 * A field type can be on the next line, so the name can take the next field name as its type.
 */
fun findAttributeOwnerBefore(member: PrismaFieldAttributeOwner): PrismaFieldAttributeOwner? {
  val name = member.firstChild?.takeIf { it.elementType == PrismaElementTypes.IDENTIFIER } ?: return null
  val afterName = name.skipWhitespacesForwardWithoutNewLines()
  if (afterName != null && afterName !is PsiWhiteSpace && afterName !is PsiErrorElement) return null
  val previous = member.skipWhitespacesBackwardWithoutNewLines() as? PrismaFieldAttributeOwner ?: return null
  return previous.takeIf { it.elementType == member.elementType }
}

fun isFieldExpression(function: PrismaFunctionCall): Boolean =
  function.pathExpression.resolve() is PrismaFieldDeclaration