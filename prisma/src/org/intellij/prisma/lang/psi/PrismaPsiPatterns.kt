package org.intellij.prisma.lang.psi

import com.intellij.codeInsight.completion.CompletionUtil
import com.intellij.patterns.ObjectPattern
import com.intellij.patterns.PatternCondition
import com.intellij.patterns.PlatformPatterns.psiElement
import com.intellij.patterns.PsiElementPattern
import com.intellij.psi.PsiElement
import com.intellij.psi.TokenType
import com.intellij.psi.util.elementType
import com.intellij.psi.util.parentOfType
import com.intellij.psi.util.prevLeaf
import com.intellij.util.ProcessingContext
import org.intellij.prisma.ide.completion.PRISMA_ENTITY_DECLARATION
import org.intellij.prisma.lang.PrismaConstants
import org.intellij.prisma.lang.prismaDialect
import org.intellij.prisma.lang.types.PrismaType
import org.intellij.prisma.lang.types.unwrapOptionalType

object PrismaPsiPatterns {
  /**
   * Accepts the keyword of a generic block at the top level or in a `namespace` block.
   * An identifier that is not a reserved keyword starts a generic block, so the typed prefix of a keyword is such a block.
   */
  val topKeyword: PsiElementPattern.Capture<PsiElement> =
    psiElement(PrismaElementTypes.BLOCK_KEYWORD).withParent(
      psiElement(PrismaGenericBlockDeclaration::class.java).withParent(
        psiElement().andOr(psiElement(PrismaFile::class.java), psiElement(PrismaNamespaceBlock::class.java))
      )
    )

  /**
   * Accepts an element of a file whose dialect has `datasource` and `generator` blocks.
   */
  val inDialectWithDatasources: PsiElementPattern.Capture<PsiElement> = psiElement().with("inDialectWithDatasources") { element ->
    element.containingFile?.prismaDialect?.hasDatasources != false
  }

  /**
   * Accepts an element of a file whose dialect has the Prisma 7 elements that Prisma 8 does not have,
   * see [org.intellij.prisma.lang.PrismaDialect.hasPrisma7OnlyElements].
   */
  val inDialectWithPrisma7OnlyElements: PsiElementPattern.Capture<PsiElement> =
    psiElement().with("inDialectWithPrisma7OnlyElements") { element ->
      element.containingFile?.prismaDialect?.hasPrisma7OnlyElements != false
    }

  val typeReference: PsiElementPattern.Capture<PsiElement> =
    psiElement(PrismaElementTypes.IDENTIFIER).withParent(psiElement(PrismaTypeReference::class.java))

  val datasourceField: PsiElementPattern.Capture<PsiElement> =
    psiElement()
      .withParent(PrismaKeyValue::class.java)
      .withSuperParent(3, PrismaDatasourceDeclaration::class.java)

  val generatorField: PsiElementPattern.Capture<PsiElement> =
    psiElement()
      .withParent(PrismaKeyValue::class.java)
      .withSuperParent(3, PrismaGeneratorDeclaration::class.java)

  fun withGeneratorProvider(expectedProviderType: String): PsiElementPattern.Capture<PsiElement> =
    psiElement().with("withGeneratorProvider") { element ->
      val file = CompletionUtil.getOriginalOrSelf(element).containingFile as? PrismaFile ?: return@with false
      expectedProviderType in file.metadata.generatorProviderTypes
    }

  val newLine: PsiElementPattern.Capture<PsiElement> = psiElement().with("newLine") { element ->
    element.elementType == TokenType.WHITE_SPACE && element.textContains('\n')
  }

  val prismaSchemaDeclaration: PsiElementPattern.Capture<out PsiElement> =
    psiElement(PrismaStringLiteralExpression::class.java)
      .withParent(PrismaArrayExpression::class.java)
      .withSuperParent(
        2,
        psiElement(PrismaKeyValue::class.java).withName(PrismaConstants.DatasourceFields.SCHEMAS)
      )

  /**
   * Accepts an element of a field whose type matches [predicate].
   * A name after a field on the same line parses as the next field, so the field before it counts, see [findAttributeOwnerBefore].
   */
  fun withFieldType(unwrapOptional: Boolean = false, predicate: (PrismaType, PsiElement) -> Boolean): PsiElementPattern.Capture<PsiElement> {
    return psiElement().with("withFieldType") { element ->
      element
        .parentOfType<PrismaFieldDeclaration>(true)
        ?.let { findAttributeOwnerBefore(it) as? PrismaFieldDeclaration ?: it }
        ?.type
        ?.let { if (unwrapOptional) it.unwrapOptionalType() else it }
        ?.let { predicate(it, element) }
      ?: false
    }
  }

  fun namedArgument(name: String): PsiElementPattern.Capture<out PsiElement> {
    return psiElement(PrismaNamedArgument::class.java).with("namedArgument") { element ->
      element.identifier.textMatches(name)
    }
  }

  /**
   * Accepts an element in a declaration of one of [declarationClasses].
   * In a contract mixin, the declaration kind of the mixin keyword counts: a `model mixin` declares model members.
   */
  fun insideEntityDeclaration(vararg declarationClasses: Class<out PrismaEntityDeclaration>): PsiElementPattern.Capture<out PsiElement> {
    return psiElement().with("insideEntityDeclaration") { element, context ->
      val declarationClass =
        (context?.get(PRISMA_ENTITY_DECLARATION) ?: element.parentOfType<PrismaEntityDeclaration>())?.javaClass
        ?: element.parentOfType<PrismaMixinDeclaration>()?.memberDeclarationClass
        ?: return@with false
      declarationClasses.any { it.isAssignableFrom(declarationClass) }
    }
  }
}

fun <T : PsiElement, Self : ObjectPattern<T, Self>> ObjectPattern<T, Self>.afterNewLine(): Self =
  with("afterNewLine") { element, context ->
    val prev = element.skipWhitespacesBackwardWithoutNewLines() ?: return@with true
    PrismaPsiPatterns.newLine.accepts(prev, context)
  }

fun <T : PsiElement, Self : ObjectPattern<T, Self>> ObjectPattern<T, Self>.afterLeafNewLine(): Self =
  with("afterLeafNewLine") { element, context ->
    val prev = element.prevLeaf() ?: return@with true
    PrismaPsiPatterns.newLine.accepts(prev, context)
  }

fun <T : PsiElement, Self : ObjectPattern<T, Self>, P : PsiElement> ObjectPattern<T, Self>.afterSiblingNewLinesAware(
  pattern: PsiElementPattern.Capture<P>,
): Self =
  with("afterSiblingWithoutNewLines") { element, context ->
    val prev = element.skipWhitespacesBackwardWithoutNewLines() ?: return@with true
    pattern.accepts(prev, context)
  }

fun <T : Any, Self : ObjectPattern<T, Self>> ObjectPattern<T, Self>.with(name: String, cond: (T) -> Boolean): Self =
  with(object : PatternCondition<T>(name) {
    override fun accepts(t: T, context: ProcessingContext?): Boolean = cond(t)
  })

fun <T : Any, Self : ObjectPattern<T, Self>> ObjectPattern<T, Self>.with(
  name: String,
  cond: (T, ProcessingContext?) -> Boolean,
): Self = with(object : PatternCondition<T>(name) {
  override fun accepts(t: T, context: ProcessingContext?): Boolean = cond(t, context)
})
