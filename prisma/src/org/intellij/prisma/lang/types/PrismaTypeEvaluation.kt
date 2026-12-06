package org.intellij.prisma.lang.types

import com.intellij.openapi.project.DumbService
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.PsiModificationTracker
import org.intellij.prisma.lang.PrismaConstants.PrimitiveTypes
import org.intellij.prisma.lang.prismaDialect
import org.intellij.prisma.lang.psi.PrismaFieldType
import org.intellij.prisma.lang.psi.PrismaListType
import org.intellij.prisma.lang.psi.PrismaNullableElementListType
import org.intellij.prisma.lang.psi.PrismaNullableElementOptionalListType
import org.intellij.prisma.lang.psi.PrismaOptionalType
import org.intellij.prisma.lang.psi.PrismaTypeAlias
import org.intellij.prisma.lang.psi.PrismaTypeReference
import org.intellij.prisma.lang.psi.PrismaTypeSignature
import org.intellij.prisma.lang.psi.PrismaUnsupportedOptionalListType

/**
 * The cached value of the type of [context].
 * A declaration of another file can shadow a scalar type, and the evaluation skips that lookup during indexing.
 * So the value depends on each PSI change and on the indexing state.
 */
fun createCachedTypeResult(type: PrismaType, context: PsiElement): CachedValueProvider.Result<PrismaType> =
  CachedValueProvider.Result.create(
    type,
    PsiModificationTracker.MODIFICATION_COUNT,
    DumbService.getInstance(context.project).modificationTracker,
  )

fun createTypeFromSignature(element: PrismaTypeSignature): PrismaType {
  val type: PrismaType = when (element) {
    is PrismaFieldType -> createTypeFromFieldType(element)
    else -> PrismaAnyType
  }

  return when (element) {
    is PrismaNullableElementListType -> PrismaListType(PrismaOptionalType(type))
    is PrismaNullableElementOptionalListType -> PrismaOptionalType(PrismaListType(PrismaOptionalType(type)))
    is PrismaUnsupportedOptionalListType -> PrismaOptionalType(PrismaListType(type))
    is PrismaListType -> PrismaListType(type)
    is PrismaOptionalType -> PrismaOptionalType(type)
    else -> type
  }
}

private fun createTypeFromFieldType(element: PrismaFieldType): PrismaType {
  val typeReference = element.typeReference
  val unsupportedType = typeReference.unsupportedType
  if (unsupportedType != null) {
    val value = unsupportedType.stringLiteral?.text
      ?.let { StringUtil.unquoteString(it) }.orEmpty()
    return PrismaUnsupportedType(value)
  }

  val name = typeReference.referenceName ?: return PrismaAnyType
  val space = typeReference.spaceQualifierName
  val namespace = typeReference.namespaceQualifierName
  if (space != null || namespace != null) {
    // A qualified name is the name of a declaration, also when its last segment is the name of a primitive type
    val qualifiedName = listOfNotNull(space?.let { "$it:" }, namespace?.let { "$it." }, name).joinToString("")
    return PrismaReferencedType(qualifiedName, element)
  }

  val primitiveType = findPrimitiveType(name)
  if (primitiveType == null || isShadowedByDeclaration(typeReference)) return PrismaReferencedType(name, element)
  return primitiveType
}

private fun findPrimitiveType(name: String): PrismaPrimitiveType? = when (name) {
  PrimitiveTypes.INT -> PrismaIntType
  PrimitiveTypes.BIGINT -> PrismaBigIntType
  PrimitiveTypes.FLOAT -> PrismaFloatType
  PrimitiveTypes.DECIMAL -> PrismaDecimalType
  PrimitiveTypes.BOOLEAN -> PrismaBooleanType
  PrimitiveTypes.STRING -> PrismaStringType
  PrimitiveTypes.DATETIME -> PrismaDateTimeType
  PrimitiveTypes.JSON -> PrismaJsonType
  PrimitiveTypes.BYTES -> PrismaBytesType
  else -> null
}

/**
 * In Prisma 8, a declaration that the bare name of a scalar type sees comes before the scalar type.
 * A type alias does not count, because the type model does not follow an alias to its base.
 * During indexing the answer is `false`, because the resolve reads the index of the other files of the schema.
 */
private fun isShadowedByDeclaration(typeReference: PrismaTypeReference): Boolean {
  val file = typeReference.containingFile
  if (!file.prismaDialect.declarationShadowsScalarType || DumbService.isDumb(file.project)) return false
  val declaration = typeReference.resolve()
  return declaration != null && declaration !is PrismaTypeAlias
}