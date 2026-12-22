package org.intellij.prisma.lang.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.elementType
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

val PrismaTypeReference.isQualified: Boolean
  get() = spaceQualifierName != null || namespaceQualifierName != null

/**
 * The key as `prefix.name`, without the whitespace and the comments between the names.
 * Returns `null` for a key with a parser error.
 */
val PrismaCapabilityKey.keyText: String?
  get() {
    if (PsiTreeUtil.hasErrorElements(this)) return null
    return node.getChildren(CAPABILITY_KEY_PARTS).joinToString("") { it.text }
  }

private val CAPABILITY_KEY_PARTS = TokenSet.create(PrismaElementTypes.IDENTIFIER, PrismaElementTypes.DOT)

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