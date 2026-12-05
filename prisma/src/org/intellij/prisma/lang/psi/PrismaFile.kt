package org.intellij.prisma.lang.psi

import com.intellij.extapi.psi.PsiFileBase
import com.intellij.openapi.fileTypes.FileType
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider.Result
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.childrenOfType
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.PrismaLanguage
import org.intellij.prisma.lang.resolve.PrismaSchemaMetadata
import org.intellij.prisma.lang.resolve.resolveSchemaMetadata

class PrismaFile(viewProvider: FileViewProvider) : PsiFileBase(viewProvider, PrismaLanguage) {

  override fun getFileType(): FileType = PrismaFileType

  val metadata: PrismaSchemaMetadata
    get() = resolveSchemaMetadata(this)

  val declarations: List<PrismaDeclaration>
    get() = childrenOfType()

  /**
   * The entity declarations of the file, also inside a `namespace` and a `types` block, in the order of the file.
   */
  val entityDeclarations: List<PrismaEntityDeclaration>
    get() = CachedValuesManager.getCachedValue(this) { Result.create(collectEntityDeclarations(this), this) }

  /**
   * The entity declarations of the file with [name], in the order of the file.
   */
  fun findEntityDeclarations(name: String): List<PrismaEntityDeclaration> = entityDeclarationsByName[name].orEmpty()

  private val entityDeclarationsByName: Map<String, List<PrismaEntityDeclaration>>
    get() = CachedValuesManager.getCachedValue(this) {
      val declarations = mutableMapOf<String, MutableList<PrismaEntityDeclaration>>()
      for (declaration in entityDeclarations) {
        val name = declaration.name ?: continue
        declarations.getOrPut(name) { mutableListOf() }.add(declaration)
      }
      Result.create(declarations, this)
    }
}

private fun collectEntityDeclarations(
  parent: PsiElement,
  result: MutableList<PrismaEntityDeclaration> = mutableListOf(),
): List<PrismaEntityDeclaration> {
  for (child in parent.children) {
    when (child) {
      is PrismaEntityDeclaration -> result.add(child)
      is PrismaNamespaceDeclaration -> child.namespaceBlock?.let { collectEntityDeclarations(it, result) }
      is PrismaTypesDeclaration -> child.typesBlock?.let { collectEntityDeclarations(it, result) }
    }
  }
  return result
}