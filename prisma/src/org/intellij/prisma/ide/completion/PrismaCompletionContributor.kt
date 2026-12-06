package org.intellij.prisma.ide.completion

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionInitializationContext
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.patterns.PlatformPatterns.psiElement
import com.intellij.psi.util.elementType
import com.intellij.psi.util.prevLeaf
import org.intellij.prisma.ide.completion.schema.PrismaBlockAttributesProvider
import org.intellij.prisma.ide.completion.schema.PrismaDatasourceFieldsProvider
import org.intellij.prisma.ide.completion.schema.PrismaFieldAttributesProvider
import org.intellij.prisma.ide.completion.schema.PrismaGeneratorFieldsProvider
import org.intellij.prisma.ide.completion.schema.PrismaKeywordProvider
import org.intellij.prisma.ide.completion.schema.PrismaNativeTypeProvider
import org.intellij.prisma.ide.completion.schema.PrismaOperatorClassProvider
import org.intellij.prisma.ide.completion.schema.PrismaParametersProvider
import org.intellij.prisma.ide.completion.schema.PrismaPrimitiveTypeProvider
import org.intellij.prisma.ide.completion.schema.PrismaValuesProvider
import org.intellij.prisma.ide.lsp.Prisma8ServerFeature
import org.intellij.prisma.ide.lsp.isServedByPrisma8Server
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.intellij.prisma.lang.psi.PrismaPsiPatterns

class PrismaCompletionContributor : CompletionContributor() {
  init {
    extend(CompletionType.BASIC, PrismaKeywordProvider)
    extend(CompletionType.BASIC, PrismaPrimitiveTypeProvider)
    extend(CompletionType.BASIC, PrismaDatasourceFieldsProvider, needsDatasources = true)
    extend(CompletionType.BASIC, PrismaGeneratorFieldsProvider, needsDatasources = true)
    extend(CompletionType.BASIC, PrismaBlockAttributesProvider)
    extend(CompletionType.BASIC, PrismaFieldAttributesProvider)
    extend(CompletionType.BASIC, PrismaParametersProvider)
    extend(CompletionType.BASIC, PrismaValuesProvider)
    extend(CompletionType.BASIC, PrismaOperatorClassProvider)
    extend(CompletionType.BASIC, PrismaNativeTypeProvider, needsDatasources = true)
  }

  /**
   * @param needsDatasources `true` hides the [provider] in a dialect without `datasource` and `generator` blocks.
   */
  private fun extend(type: CompletionType, provider: PrismaCompletionProvider, needsDatasources: Boolean = false) {
    val pattern = if (needsDatasources) psiElement().and(provider.pattern).and(PrismaPsiPatterns.inDialectWithDatasources) else provider.pattern
    extend(type, pattern, provider)
  }

  override fun fillCompletionVariants(parameters: CompletionParameters, result: CompletionResultSet) {
    // The Prisma 8 language server knows the vocabulary of the installed database packs. Its items must not mix with the native ones.
    if (parameters.originalFile.isServedByPrisma8Server(Prisma8ServerFeature.COMPLETION)) return
    super.fillCompletionVariants(parameters, decorateResultSet(parameters, result))
  }

  override fun beforeCompletion(context: CompletionInitializationContext) {
    val element = context.file.findElementAt(context.startOffset) ?: return
    if (element.elementType == PrismaElementTypes.IDENTIFIER) {
      context.dummyIdentifier = CompletionInitializationContext.DUMMY_IDENTIFIER_TRIMMED
    }
  }

  private fun decorateResultSet(
    parameters: CompletionParameters,
    result: CompletionResultSet
  ): CompletionResultSet {
    val prefix = computePrefix(parameters, result)
    return result.withPrefixMatcher(result.prefixMatcher.cloneWithPrefix(prefix))
  }

  private fun computePrefix(
    parameters: CompletionParameters,
    result: CompletionResultSet
  ): String {
    val prefix = result.prefixMatcher.prefix
    val prev = parameters.position.prevLeaf()
    val attrPrefix = when (prev?.elementType) {
      PrismaElementTypes.AT -> "@"
      PrismaElementTypes.ATAT -> "@@"
      else -> ""
    }
    return attrPrefix + prefix
  }
}