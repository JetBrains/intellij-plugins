package org.intellij.prisma.lang.types

import com.intellij.openapi.util.text.StringUtil
import org.intellij.prisma.lang.PrismaConstants.PrimitiveTypes
import org.intellij.prisma.lang.psi.PrismaFieldType
import org.intellij.prisma.lang.psi.PrismaListType
import org.intellij.prisma.lang.psi.PrismaNullableElementListType
import org.intellij.prisma.lang.psi.PrismaNullableElementOptionalListType
import org.intellij.prisma.lang.psi.PrismaOptionalType
import org.intellij.prisma.lang.psi.PrismaTypeSignature
import org.intellij.prisma.lang.psi.PrismaUnsupportedOptionalListType
import org.intellij.prisma.lang.psi.namespaceQualifier
import org.intellij.prisma.lang.psi.spaceQualifier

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
  val space = typeReference.spaceQualifier?.text
  val namespace = typeReference.namespaceQualifier?.text
  if (space != null || namespace != null) {
    // A qualified name is the name of a declaration, also when its last segment is the name of a primitive type
    val qualifiedName = listOfNotNull(space?.let { "$it:" }, namespace?.let { "$it." }, name).joinToString("")
    return PrismaReferencedType(qualifiedName, element)
  }

  return when (name) {
    PrimitiveTypes.INT -> PrismaIntType
    PrimitiveTypes.BIGINT -> PrismaBigIntType
    PrimitiveTypes.FLOAT -> PrismaFloatType
    PrimitiveTypes.DECIMAL -> PrismaDecimalType
    PrimitiveTypes.BOOLEAN -> PrismaBooleanType
    PrimitiveTypes.STRING -> PrismaStringType
    PrimitiveTypes.DATETIME -> PrismaDateTimeType
    PrimitiveTypes.JSON -> PrismaJsonType
    PrimitiveTypes.BYTES -> PrismaBytesType
    else -> PrismaReferencedType(name, element)
  }
}