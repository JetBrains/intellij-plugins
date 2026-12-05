package org.intellij.prisma.ide.schema

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.TokenType.ERROR_ELEMENT
import com.intellij.psi.TokenType.WHITE_SPACE
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.elementType
import com.intellij.psi.util.parentOfType
import com.intellij.psi.util.parentOfTypes
import org.intellij.prisma.lang.PrismaConstants
import org.intellij.prisma.lang.presentation.PrismaPsiRenderer
import org.intellij.prisma.lang.psi.PRISMA_KEYWORDS
import org.intellij.prisma.lang.psi.PRISMA_LITERALS
import org.intellij.prisma.lang.psi.PrismaArgument
import org.intellij.prisma.lang.psi.PrismaArgumentsOwner
import org.intellij.prisma.lang.psi.PrismaArrayExpression
import org.intellij.prisma.lang.psi.PrismaBlockAttribute
import org.intellij.prisma.lang.psi.PrismaElementTypes.AT
import org.intellij.prisma.lang.psi.PrismaElementTypes.ATAT
import org.intellij.prisma.lang.psi.PrismaElementTypes.BLOCK_ATTRIBUTE
import org.intellij.prisma.lang.psi.PrismaElementTypes.DATASOURCE_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.FIELD_ATTRIBUTE
import org.intellij.prisma.lang.psi.PrismaElementTypes.FUNCTION_CALL
import org.intellij.prisma.lang.psi.PrismaElementTypes.GENERATOR_DECLARATION
import org.intellij.prisma.lang.psi.PrismaElementTypes.IDENTIFIER
import org.intellij.prisma.lang.psi.PrismaElementTypes.KEY_VALUE
import org.intellij.prisma.lang.psi.PrismaElementTypes.TYPE_REFERENCE
import org.intellij.prisma.lang.psi.PrismaElementTypes.UNSUPPORTED
import org.intellij.prisma.lang.psi.PrismaElementTypes.UNSUPPORTED_TYPE
import org.intellij.prisma.lang.psi.PrismaFieldAttribute
import org.intellij.prisma.lang.psi.PrismaFunctionCall
import org.intellij.prisma.lang.psi.PrismaKeyValue
import org.intellij.prisma.lang.psi.PrismaLiteralExpression
import org.intellij.prisma.lang.psi.PrismaMemberDeclaration
import org.intellij.prisma.lang.psi.PrismaNamedArgument
import org.intellij.prisma.lang.psi.PrismaPathExpression
import org.intellij.prisma.lang.psi.PrismaReferenceElement
import org.intellij.prisma.lang.psi.PrismaTypeReference
import org.intellij.prisma.lang.psi.PrismaUnsupportedType
import org.intellij.prisma.lang.psi.PrismaValueArgument
import org.intellij.prisma.lang.psi.findTopmostPathParent
import org.intellij.prisma.lang.psi.isKeyword
import org.intellij.prisma.lang.psi.isQualified

sealed class PrismaSchemaPath(
  open val label: String,
  open val element: PsiElement,
) {
  companion object {
    fun forElement(element: PsiElement?): PrismaSchemaPath? {
      if (element == null) {
        return null
      }
      if (element is PrismaSchemaFakeElement) {
        return PrismaSchemaFakeElementPath(element.schemaElement.label ?: return null, element)
      }

      return CachedValuesManager.getCachedValue(element) {
        CachedValueProvider.Result.create(buildPath(element), element)
      }
    }

    private fun buildPath(element: PsiElement): PrismaSchemaPath? {
      val pathElement = adjustPathElement(element) ?: return null
      return when (pathElement) {
        is PrismaArgument -> createParameterPath(pathElement)
        is PrismaLiteralExpression -> createVariantPath(pathElement)
        else -> createDeclarationPath(pathElement)
      }
    }

    private fun createParameterPath(element: PrismaArgument): PrismaSchemaParameterPath? {
      var parentElement = element.parentOfType<PrismaArgumentsOwner>() ?: return null
      var isFieldExpression = false
      if (parentElement is PrismaFunctionCall && parentElement.parent is PrismaArrayExpression) {
        parentElement = parentElement.parentOfType() ?: return null
        isFieldExpression = true
      }
      val parentPath = forElement(parentElement) as? PrismaSchemaDeclarationPath ?: return null
      return when (element) {
        is PrismaNamedArgument -> element.referenceName?.let {
          PrismaSchemaParameterPath(it, element, parentPath)
        }

        is PrismaValueArgument -> when {
          element.isDefault && !isFieldExpression -> PrismaSchemaDefaultParameterPath(element, parentPath)
          else -> null
        }

        else -> null
      }
    }

    private fun createVariantPath(element: PrismaLiteralExpression): PrismaSchemaVariantPath? {
      val parent =
        element.parentOfTypes(PrismaArgument::class, PrismaMemberDeclaration::class) ?: return null
      val parentPath = forElement(parent) ?: return null
      val label = getSchemaLabel(element) ?: return null
      return PrismaSchemaVariantPath(label, element, parentPath)
    }

    private fun createDeclarationPath(element: PsiElement): PrismaSchemaDeclarationPath? {
      val kind = getSchemaKind(element) ?: return null
      val label = getSchemaLabel(element) ?: return null
      return PrismaSchemaDeclarationPath(label, element, kind)
    }

    /**
     * Adjusts the given path element based on its type and retrieves the appropriate parent or adjusted element.
     * Usually, that means using the closest meaningful PSI element instead of a raw token.
     * This adjusted element is then used to retrieve the schema element with a matching path.
     *
     * @param element the [PsiElement] to be adjusted or inspected
     * @return the adjusted element based on its type or `null` if no valid parent is found
     */
    fun adjustPathElement(element: PsiElement): PsiElement? {
      return when (element.elementType) {
        IDENTIFIER -> findIdentifierParent(element)

        AT, ATAT, UNSUPPORTED -> element.parent

        in PRISMA_LITERALS -> element.parent

        WHITE_SPACE, ERROR_ELEMENT ->
          PsiTreeUtil.skipParentsOfType(element, PsiWhiteSpace::class.java, PsiErrorElement::class.java)

        else -> element
      }
    }

    private fun findIdentifierParent(element: PsiElement?): PsiElement? {
      val parent =
        PsiTreeUtil.skipParentsOfType(element, PsiWhiteSpace::class.java, PsiErrorElement::class.java)

      if (parent is PrismaPathExpression) {
        val pathParent = parent.findTopmostPathParent()
        if (pathParent != null) {
          return pathParent
        }
      }

      return parent
    }

    private fun getSchemaKind(element: PsiElement): PrismaSchemaKind? {
      return when (element.elementType) {
        in PRISMA_KEYWORDS -> PrismaSchemaKind.KEYWORD

        UNSUPPORTED_TYPE -> PrismaSchemaKind.PRIMITIVE_TYPE

        TYPE_REFERENCE ->
          if (element is PrismaTypeReference && !element.isQualified && element.referenceName in PrismaConstants.PrimitiveTypes.ALL) {
            PrismaSchemaKind.PRIMITIVE_TYPE
          }
          else {
            null
          }

        KEY_VALUE -> {
          val memberDeclaration = element as PrismaMemberDeclaration
          val declaration = memberDeclaration.containingDeclaration
          when (declaration?.elementType) {
            DATASOURCE_DECLARATION -> PrismaSchemaKind.DATASOURCE_FIELD
            GENERATOR_DECLARATION -> PrismaSchemaKind.GENERATOR_FIELD
            else -> null
          }
        }

        BLOCK_ATTRIBUTE -> PrismaSchemaKind.BLOCK_ATTRIBUTE
        FIELD_ATTRIBUTE -> PrismaSchemaKind.FIELD_ATTRIBUTE

        FUNCTION_CALL -> PrismaSchemaKind.FUNCTION

        else -> null
      }
    }

    fun getSchemaLabel(element: PsiElement): String? {
      val psiRenderer = PrismaPsiRenderer()
      return when {
        element.isKeyword -> element.text
        element is PrismaTypeReference -> psiRenderer.build(element)
        element is PrismaBlockAttribute -> "@@${psiRenderer.build(element.pathExpression)}"
        element is PrismaFieldAttribute -> "@${psiRenderer.build(element.pathExpression)}"
        element is PrismaUnsupportedType -> PrismaConstants.PrimitiveTypes.UNSUPPORTED
        element is PrismaKeyValue -> psiRenderer.build(element.identifier)
        element is PrismaReferenceElement -> element.referenceName
        element is PrismaFunctionCall -> psiRenderer.build(element.pathExpression)
        element is PrismaLiteralExpression -> element.value?.toString()
        element is PsiNamedElement -> element.name
        else -> null
      }
    }
  }
}

class PrismaSchemaDeclarationPath(
  label: String,
  element: PsiElement,
  val kind: PrismaSchemaKind,
) : PrismaSchemaPath(label, element)

class PrismaSchemaFakeElementPath(
  label: String,
  override val element: PrismaSchemaFakeElement,
) : PrismaSchemaPath(label, element)

open class PrismaSchemaParameterPath(
  label: String,
  element: PsiElement,
  val parent: PrismaSchemaDeclarationPath,
) : PrismaSchemaPath(label, element)

class PrismaSchemaDefaultParameterPath(
  element: PsiElement,
  parent: PrismaSchemaDeclarationPath,
) : PrismaSchemaParameterPath("#DEFAULT", element, parent)

class PrismaSchemaVariantPath(
  label: String,
  element: PsiElement,
  val parent: PrismaSchemaPath,
) : PrismaSchemaPath(label, element)
