// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.refactoring

import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider.withTypeEvaluationLocation
import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.openapi.util.TextRange
import com.intellij.polySymbols.search.PolySymbolUsageQueries
import com.intellij.psi.PsiFile
import com.intellij.psi.search.SearchScope
import com.intellij.refactoring.util.TextOccurrencesUtilBase
import org.angular2.entities.Angular2Directive
import org.angular2.entities.Angular2DirectiveSelectorSymbol
import org.angular2.entities.Angular2EntitiesProvider
import org.angular2.naming.Angular2FileNameConvention
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * The selector of a component or a directive that the Angular CLI derives from the class name.
 *
 * A component gets the element selector `<prefix>-<name>`, like `app-user-profile` for `UserProfile` or `UserProfileComponent`.
 * A directive gets the attribute selector `[<prefix><Name>]`, like `[appHighlight]` for `Highlight` or `HighlightDirective`.
 * The prefix is optional. A selector of another form, or with more than one part, has no rename.
 * An attribute selector that is also the name of an input or an output has no rename.
 */
internal class Angular2SelectorRename private constructor(
  private val jsClass: TypeScriptClass,
  private val directive: Angular2Directive,
  private val symbol: Angular2DirectiveSelectorSymbol,
  private val prefix: String,
  private val isElementSelector: Boolean,
  private val classType: String,
) {

  val oldSelector: String get() = symbol.name

  /**
   * Gives the selector for the new class name, or `null` when the new class name has only the type, like `Component`.
   */
  fun newSelector(newClassName: String): String? {
    val name = removeClassType(newClassName, classType) ?: return null
    return if (isElementSelector)
      listOf(prefix, Angular2FileNameConvention.dasherize(name)).filter { it.isNotEmpty() }.joinToString("-")
    else if (prefix.isEmpty())
      name.replaceFirstChar { it.lowercaseChar() }
    else
      prefix + name
  }

  /**
   * Tells if another component or directive has [newSelector], like a component of a library.
   * Two components with one element selector break a template that uses the selector.
   */
  fun isUsedByOtherDirective(newSelector: String): Boolean =
    withTypeEvaluationLocation(jsClass) {
      val project = jsClass.project
      val candidates = if (isElementSelector)
        Angular2EntitiesProvider.findElementDirectivesCandidates(project, newSelector)
      else
        Angular2EntitiesProvider.findAttributeDirectivesCandidates(project, newSelector)
      candidates.any { it.sourceElement != directive.sourceElement }
    }

  /**
   * Gives the ranges of the selector in [scope]: the declaration in the decorator and each use in a template.
   * A range in an inline template is a range in the file of the template string.
   */
  fun findUsages(scope: SearchScope): List<Pair<PsiFile, TextRange>> {
    val project = symbol.sourceElement.project
    val injectedLanguageManager = InjectedLanguageManager.getInstance(project)
    return PolySymbolUsageQueries.buildPolySymbolUsagesQueries(symbol, project, scope)
      .flatMap { it.findAll() }
      .map { usage ->
        injectedLanguageManager.getTopLevelFile(usage.file) to injectedLanguageManager.injectedToHost(usage.file, usage.range)
      }
      .distinct()
  }

  /**
   * Gives the ranges of the selector text in the strings and the comments of [scope], like `By.css('app-user-profile')`.
   * A range is a range in the file. The text must not continue with a character of a selector name, like `app-user-profile-list`.
   */
  fun findTextUsages(scope: SearchScope): List<Pair<PsiFile, TextRange>> {
    val result = ConcurrentLinkedQueue<Pair<PsiFile, TextRange>>()
    TextOccurrencesUtilBase.processUsagesInStringsAndComments(jsClass, scope, oldSelector, true) { commentOrLiteral, range ->
      val text = commentOrLiteral.text
      if (!isSelectorNamePart(text.getOrNull(range.startOffset - 1)) && !isSelectorNamePart(text.getOrNull(range.endOffset))) {
        result.add(commentOrLiteral.containingFile to range.shiftRight(commentOrLiteral.textRange.startOffset))
      }
      true
    }
    return result.distinct()
  }

  private fun isSelectorNamePart(char: Char?): Boolean =
    char != null && (char.isLetterOrDigit() || char == '-' || char == '_')

  companion object {
    fun of(jsClass: TypeScriptClass): Angular2SelectorRename? =
      withTypeEvaluationLocation(jsClass) { create(jsClass) }

    private fun create(jsClass: TypeScriptClass): Angular2SelectorRename? {
      val className = jsClass.name ?: return null
      val directive = Angular2EntitiesProvider.getDirective(jsClass) ?: return null
      val simpleSelector = directive.selector.simpleSelectorsWithPsi.singleOrNull()
                             ?.takeIf { it.notSelectors.isEmpty() }
                           ?: return null
      val symbol = if (directive.isComponent)
        simpleSelector.element?.takeIf { simpleSelector.attributes.isEmpty() }
      else
        simpleSelector.attributes.singleOrNull()?.takeIf { simpleSelector.element == null && !isBindingName(directive, it.name) }
      if (symbol == null) return null
      val fileName = jsClass.containingFile.virtualFile?.nameWithoutExtension
      val classType = listOfNotNull(if (directive.isComponent) "Component" else "Directive",
                                    fileName?.let { Angular2FileNameConvention.classTypeOfFileName(it) })
                        .firstOrNull { removeClassType(className, it) != null && className.endsWith(it) }
                      ?: ""
      val name = removeClassType(className, classType) ?: return null
      val prefix = if (directive.isComponent)
        elementSelectorPrefix(symbol.name, Angular2FileNameConvention.dasherize(name))
      else
        attributeSelectorPrefix(symbol.name, name)
      return prefix?.let { Angular2SelectorRename(jsClass, directive, symbol, it, directive.isComponent, classType) }
    }

    private val ELEMENT_PREFIX = Regex("[a-z][a-z\\d-]*")
    private val ATTRIBUTE_PREFIX = Regex("[a-z][a-zA-Z\\d]*")

    /**
     * An input or an output with the name of the attribute selector, like `appHighlight` or `appHighlightChange`,
     * shares the attribute in a template. The rename of the selector alone breaks such a binding.
     */
    private fun isBindingName(directive: Angular2Directive, selector: String): Boolean =
      directive.inputs.any { it.name == selector } || directive.outputs.any { it.name == selector || it.name == selector + "Change" }

    private fun removeClassType(className: String, classType: String): String? =
      className.removeSuffix(classType).takeIf { it.isNotEmpty() }

    private fun elementSelectorPrefix(selector: String, name: String): String? =
      when {
        selector == name -> ""
        selector.endsWith("-$name") -> selector.removeSuffix("-$name").takeIf { ELEMENT_PREFIX.matches(it) }
        else -> null
      }

    private fun attributeSelectorPrefix(selector: String, name: String): String? =
      when {
        selector == name.replaceFirstChar { it.lowercaseChar() } -> ""
        selector.endsWith(name) -> selector.removeSuffix(name).takeIf { ATTRIBUTE_PREFIX.matches(it) }
        else -> null
      }
  }
}
