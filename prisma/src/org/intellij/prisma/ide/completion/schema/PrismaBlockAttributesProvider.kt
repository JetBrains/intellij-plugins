package org.intellij.prisma.ide.completion.schema

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.patterns.ElementPattern
import com.intellij.patterns.PlatformPatterns.psiElement
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.parentOfType
import com.intellij.util.ProcessingContext
import org.intellij.prisma.ide.completion.collectExistingAttributeNames
import org.intellij.prisma.ide.schema.PrismaSchemaKind
import org.intellij.prisma.ide.schema.builder.PrismaSchemaElement
import org.intellij.prisma.lang.PrismaConstants.BlockAttributes
import org.intellij.prisma.lang.PrismaConstants.FieldAttributes
import org.intellij.prisma.lang.psi.PrismaBlockAttribute
import org.intellij.prisma.lang.psi.PrismaDeclaration
import org.intellij.prisma.lang.psi.PrismaElementTypes.AT
import org.intellij.prisma.lang.psi.PrismaElementTypes.ATAT
import org.intellij.prisma.lang.psi.PrismaEnumDeclaration
import org.intellij.prisma.lang.psi.PrismaEnumDeclarationBlock
import org.intellij.prisma.lang.psi.PrismaEnumValueDeclaration
import org.intellij.prisma.lang.psi.PrismaFieldAttribute
import org.intellij.prisma.lang.psi.PrismaFieldDeclaration
import org.intellij.prisma.lang.psi.PrismaFieldDeclarationBlock
import org.intellij.prisma.lang.psi.PrismaMixinDeclaration
import org.intellij.prisma.lang.psi.PrismaModelDeclaration
import org.intellij.prisma.lang.psi.PrismaPsiPatterns

object PrismaBlockAttributesProvider : PrismaSchemaCompletionProvider() {
  override val kind: PrismaSchemaKind = PrismaSchemaKind.BLOCK_ATTRIBUTE

  override val pattern: ElementPattern<out PsiElement> =
    psiElement().andOr(
      psiElement().withParent(
        psiElement().andOr(
          psiElement(PrismaFieldDeclaration::class.java),
          psiElement(PrismaEnumValueDeclaration::class.java),
        )
      ),
      psiElement().withSuperParent(
        2,
        psiElement().andOr(
          psiElement(PrismaFieldAttribute::class.java),
          psiElement(PrismaBlockAttribute::class.java),
        )
      ),
      // A lone `@name` member is an invalid member error
      psiElement().withParent(
        psiElement(PsiErrorElement::class.java).withParent(
          psiElement().andOr(
            psiElement(PrismaFieldDeclarationBlock::class.java),
            psiElement(PrismaEnumDeclarationBlock::class.java),
          )
        )
      ),
    )
      .and(PrismaPsiPatterns.insideEntityDeclaration(PrismaModelDeclaration::class.java, PrismaEnumDeclaration::class.java))
      .afterLeafSkipping(psiElement().withElementType(TokenSet.create(AT, ATAT)), PrismaPsiPatterns.newLine)

  override fun collectSchemaElements(
    parameters: CompletionParameters,
    context: ProcessingContext
  ): Collection<PrismaSchemaElement> {
    // A member of a contract mixin has no containing declaration
    val position = parameters.originalPosition
    val declaration = position?.parentOfType<PrismaDeclaration>() ?: position?.parentOfType<PrismaMixinDeclaration>() ?: return emptyList()
    val excluded = mutableSetOf<String>()
    val existingAttributes = collectExistingAttributeNames(declaration)
    excluded.addAll(existingAttributes) // skip already used block attributes

    if (FieldAttributes.ID in existingAttributes) {
      excluded.add(BlockAttributes.ID)
    }

    return super.collectSchemaElements(parameters, context).filter { it.label !in excluded }
  }
}