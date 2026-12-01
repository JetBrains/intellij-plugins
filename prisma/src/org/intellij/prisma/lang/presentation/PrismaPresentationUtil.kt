package org.intellij.prisma.lang.presentation

import com.intellij.navigation.ItemPresentation
import com.intellij.psi.PsiElement
import com.intellij.psi.TokenType
import org.intellij.prisma.PrismaIcons
import org.intellij.prisma.ide.schema.PrismaSchemaKind
import org.intellij.prisma.ide.schema.builder.PrismaSchemaDeclaration
import org.intellij.prisma.ide.schema.builder.PrismaSchemaElement
import org.intellij.prisma.ide.schema.builder.PrismaSchemaParameter
import org.intellij.prisma.ide.schema.builder.PrismaSchemaVariant
import org.intellij.prisma.lang.psi.PRISMA_COMMENTS
import org.intellij.prisma.lang.psi.PrismaElement
import org.intellij.prisma.lang.psi.PrismaEnumDeclaration
import org.intellij.prisma.lang.psi.PrismaFieldDeclaration
import org.intellij.prisma.lang.psi.PrismaKeyValue
import org.intellij.prisma.lang.psi.PrismaKeyValueDeclaration
import org.intellij.prisma.lang.psi.PrismaMixinDeclaration
import org.intellij.prisma.lang.psi.PrismaNamespaceDeclaration
import org.intellij.prisma.lang.psi.PrismaMemberDeclaration
import org.intellij.prisma.lang.psi.PrismaNamedElement
import org.intellij.prisma.lang.psi.PrismaTableEntityDeclaration
import org.intellij.prisma.lang.psi.PrismaTypeAlias
import org.intellij.prisma.lang.types.typeText
import javax.swing.Icon

fun getPresentation(element: PrismaElement): ItemPresentation = object : ItemPresentation {
  override fun getPresentableText(): String? {
    if (element is PrismaNamedElement) {
      return buildString {
        // A contract block or mixin can have no name, as in `client { … }` or `namespace mixin { … }`; its keyword names it
        append((element.name ?: keywordText(element)).orEmpty())

        if (element is PrismaFieldDeclaration) {
          val typeText = element.type.typeText
          if (typeText.isNotBlank()) {
            append(": ")
            append(typeText)
          }
        }
      }
    }

    return null
  }

  override fun getLocationString(): String = element.containingFile.name

  override fun getIcon(unused: Boolean): Icon? = element.getIcon(0)
}

/**
 * The first non-empty leaf or node of [element] that is no whitespace or comment: the keyword.
 * An empty error element, as of `namespace mixin`, can come before the keyword.
 */
private fun keywordText(element: PsiElement): String? =
  element.node.getChildren(null).firstOrNull {
    it.textLength > 0 && it.elementType != TokenType.WHITE_SPACE && it.elementType !in PRISMA_COMMENTS
  }?.text

val PrismaNamedElement.icon: Icon?
  get() = when (this) {
    is PrismaTableEntityDeclaration -> PrismaIcons.TYPE
    is PrismaKeyValueDeclaration -> PrismaIcons.KEY_VALUE
    is PrismaEnumDeclaration -> PrismaIcons.ENUM
    is PrismaTypeAlias -> PrismaIcons.ALIAS
    is PrismaNamespaceDeclaration -> PrismaIcons.NAMESPACE
    is PrismaMixinDeclaration -> PrismaIcons.MIXIN
    is PrismaKeyValue -> PrismaIcons.KEY_VALUE
    is PrismaMemberDeclaration -> PrismaIcons.FIELD
    else -> null
  }

val PrismaSchemaElement.icon: Icon?
  get() = when (this) {
    is PrismaSchemaParameter -> PrismaIcons.PARAMETER

    is PrismaSchemaDeclaration -> when (kind) {
      PrismaSchemaKind.PRIMITIVE_TYPE -> PrismaIcons.TYPE
      PrismaSchemaKind.GENERATOR_FIELD, PrismaSchemaKind.DATASOURCE_FIELD -> PrismaIcons.KEY_VALUE
      PrismaSchemaKind.BLOCK_ATTRIBUTE, PrismaSchemaKind.FIELD_ATTRIBUTE -> PrismaIcons.ATTRIBUTE
      PrismaSchemaKind.FUNCTION -> PrismaIcons.FUNCTION
      else -> null
    }

    is PrismaSchemaVariant -> PrismaIcons.FIELD
  }

