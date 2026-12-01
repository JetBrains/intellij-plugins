package org.intellij.prisma.ide.completion.schema

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.util.ProcessingContext
import org.intellij.prisma.ide.schema.PrismaSchemaKind
import org.intellij.prisma.ide.schema.builder.PrismaSchemaElement
import org.intellij.prisma.lang.PrismaConstants.Keywords
import org.intellij.prisma.lang.prismaDialect
import org.intellij.prisma.lang.psi.PrismaPsiPatterns

object PrismaKeywordProvider : PrismaSchemaCompletionProvider() {
  override val kind: PrismaSchemaKind = PrismaSchemaKind.KEYWORD

  override val pattern = PrismaPsiPatterns.topKeyword

  override fun createLookupElement(
    schemaElement: PrismaSchemaElement,
    parameters: CompletionParameters,
    context: ProcessingContext
  ): LookupElementBuilder? {
    if (schemaElement.label in DATASOURCE_KEYWORDS && !parameters.originalFile.prismaDialect.hasDatasources) return null
    return super.createLookupElement(schemaElement, parameters, context)?.bold()
  }
}

private val DATASOURCE_KEYWORDS = setOf(Keywords.DATASOURCE, Keywords.GENERATOR)
