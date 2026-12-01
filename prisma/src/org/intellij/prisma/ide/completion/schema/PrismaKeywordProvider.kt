package org.intellij.prisma.ide.completion.schema

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.util.ProcessingContext
import org.intellij.prisma.ide.schema.PrismaSchemaFakeElement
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
    val label = schemaElement.label ?: return null
    if (label in DATASOURCE_KEYWORDS && !parameters.originalFile.prismaDialect.hasDatasources) return null
    // A typed prefix opens a generic block, and the insertion makes the block invalid. So the file is the parent.
    val element = PrismaSchemaFakeElement.createForCompletion(parameters.originalFile, schemaElement)
    return createLookupElement(label, schemaElement, element).bold()
  }
}

private val DATASOURCE_KEYWORDS = setOf(Keywords.DATASOURCE, Keywords.GENERATOR)
