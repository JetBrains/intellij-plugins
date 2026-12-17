// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.refactoring

import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.lang.javascript.refactoring.JSDefaultRenameProcessor
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.search.SearchScope
import com.intellij.refactoring.listeners.RefactoringElementListener
import com.intellij.refactoring.rename.DelegatingHeadlessRenamePsiElementProcessor
import com.intellij.refactoring.util.MoveRenameUsageInfo
import com.intellij.usageView.UsageInfo
import org.angular2.Angular2DecoratorUtil.COMPONENT_DEC
import org.angular2.Angular2DecoratorUtil.DIRECTIVE_DEC
import org.angular2.Angular2DecoratorUtil.findDecorator
import org.angular2.lang.Angular2Bundle

/**
 * Renames a component or a directive class, and with it the selector that the Angular CLI derives from the class name.
 * See [Angular2SelectorRename] for the selector forms.
 *
 * The selector is a symbol, which the symbol rename renames, and the class is a PSI element, which this rename renames.
 * So the processor adds each use of the selector to the usages of the class as an [Angular2SelectorUsage],
 * and replaces the text of these usages after the rename of the class.
 * A search in comments and strings also adds the selector text in strings, like `By.css('app-user-profile')`.
 *
 * A rename of the class asks if the selector gets the new name too. [JSDefaultRenameProcessor] prepares the rest of
 * the rename, because the rename prepares the class with each processor of the class.
 * A rename of the class file renames the selector with no question, because the class follows the file.
 */
class Angular2DirectiveRenameProcessor : JSDefaultRenameProcessor(), DelegatingHeadlessRenamePsiElementProcessor {

  override fun canProcessElement(element: PsiElement): Boolean =
    element is TypeScriptClass && findDecorator(element, COMPONENT_DEC, DIRECTIVE_DEC) != null

  override fun prepareRenaming(element: PsiElement, newName: String, allRenames: MutableMap<PsiElement, String>, scope: SearchScope) {
    askForSelector(element, newName, askUser = true)
  }

  override fun substituteElementToRenameHeadless(element: PsiElement): PsiElement? =
    substituteElementToRename(element, null as Editor?, askUser = false)

  override fun prepareRenamingHeadless(element: PsiElement, newName: String, allRenames: MutableMap<PsiElement, String>) {
    askForSelector(element, newName, askUser = false)
  }

  /**
   * Asks if the selector gets the new name too. A headless rename does not ask, and renames the selector.
   * A selector of another component or directive keeps the old selector with no question.
   *
   * The answer stays on the class until the rename of the class, also after a cancelled rename.
   * So a later rename of the class file keeps a selector that the user wants to keep.
   */
  private fun askForSelector(element: PsiElement, newName: String, askUser: Boolean) {
    element.putUserData(RENAME_SELECTOR_KEY, null)
    val selectorRename = (element as? TypeScriptClass)?.let { Angular2SelectorRename.of(it) } ?: return
    val newSelector = selectorRename.newSelector(newName) ?: return
    if (newSelector == selectorRename.oldSelector) return
    val renameSelector = !selectorRename.isUsedByOtherDirective(newSelector) && (!askUser || Messages.showYesNoDialog(
      element.project,
      Angular2Bundle.message("angular.refactor.rename.selector.message", selectorRename.oldSelector, newSelector),
      Angular2Bundle.message("angular.refactor.rename.selector.title"),
      Messages.getQuestionIcon()) == Messages.YES)
    element.putUserData(RENAME_SELECTOR_KEY, renameSelector)
  }

  override fun findReferences(element: PsiElement, searchScope: SearchScope, searchInCommentsAndStrings: Boolean): Collection<PsiReference> {
    val references = super.findReferences(element, searchScope, searchInCommentsAndStrings)
    if (element.getUserData(RENAME_SELECTOR_KEY) == false) return references
    val selectorRename = (element as? TypeScriptClass)?.let { Angular2SelectorRename.of(it) } ?: return references
    val usages = selectorRename.findUsages(searchScope)
    val textUsages = if (searchInCommentsAndStrings) selectorRename.findTextUsages(searchScope) - usages.toSet() else emptyList()
    return references +
           usages.map { (file, range) -> Angular2SelectorUsage(file, range, selectorRename, isNonCodeUsage = false) } +
           textUsages.map { (file, range) -> Angular2SelectorUsage(file, range, selectorRename, isNonCodeUsage = true) }
  }

  /**
   * Gives a code usage for a use of the selector in a template, and a usage in a comment or a string for a text usage.
   * The usage has no PSI target, and a default usage with no PSI target is always a usage in a comment or a string,
   * which opens the preview of the rename.
   */
  override fun createUsageInfo(element: PsiElement, ref: PsiReference, referenceElement: PsiElement): UsageInfo =
    if (ref is Angular2SelectorUsage)
      Angular2SelectorUsageInfo(ref, element)
    else
      super.createUsageInfo(element, ref, referenceElement)

  /**
   * Renames the class, then replaces the selector. A rename of the class file asks nothing, so the check for a selector
   * of another component or directive applies here too.
   */
  override fun renameElement(element: PsiElement, newName: String, usages: Array<UsageInfo>, listener: RefactoringElementListener?) {
    element.putUserData(RENAME_SELECTOR_KEY, null)
    val (selectorUsages, otherUsages) = usages.partition { it is Angular2SelectorUsageInfo }
    val selectorRename = selectorUsages.firstNotNullOfOrNull { (it as? Angular2SelectorUsageInfo)?.selectorRename }
    val newSelector = selectorRename?.newSelector(newName)?.takeIf { !selectorRename.isUsedByOtherDirective(it) }
    super.renameElement(element, newName, otherUsages.toTypedArray(), listener)
    if (selectorRename != null && newSelector != null) {
      replaceSelector(selectorUsages, selectorRename.oldSelector, newSelector)
    }
  }

  /**
   * Replaces the text of each usage, from the last one in a file to the first one, so a replacement does not move the next range.
   * The range of a usage follows the edits of the class rename, because [UsageInfo.getSegment] is a smart range.
   */
  private fun replaceSelector(usages: List<UsageInfo>, oldSelector: String, newSelector: String) {
    val documentManager = usages.firstOrNull()?.project?.let { PsiDocumentManager.getInstance(it) } ?: return
    usages
      .mapNotNull { usage -> usage.file?.let { file -> usage.segment?.let { file to TextRange.create(it) } } }
      .groupBy({ it.first }, { it.second })
      .forEach { (file, ranges) ->
        val document = documentManager.getDocument(file) ?: return@forEach
        documentManager.doPostponedOperationsAndUnblockDocument(document)
        for (range in ranges.distinct().sortedByDescending { it.startOffset }) {
          if (range.endOffset <= document.textLength && document.getText(range).equals(oldSelector, ignoreCase = true)) {
            document.replaceString(range.startOffset, range.endOffset, newSelector)
          }
        }
        documentManager.commitDocument(document)
      }
  }

  /**
   * A use of the selector in [file], with no PSI target. [Angular2DirectiveRenameProcessor.renameElement] replaces its text.
   *
   * @param isNonCodeUsage true for the selector text in a comment or a string
   */
  private class Angular2SelectorUsage(file: PsiFile, range: TextRange, val selectorRename: Angular2SelectorRename, val isNonCodeUsage: Boolean)
    : PsiReferenceBase<PsiFile>(file, range, true) {
    override fun resolve(): PsiElement? = null
  }

  /**
   * The usage of an [Angular2SelectorUsage]. It keeps the selector rename, because an earlier rename can move the text
   * before the usage, and then [UsageInfo.getReference] gives no reference.
   */
  private class Angular2SelectorUsageInfo(reference: Angular2SelectorUsage, referencedElement: PsiElement)
    : MoveRenameUsageInfo(reference.element, reference, reference.rangeInElement.startOffset, reference.rangeInElement.endOffset,
                          referencedElement, reference.isNonCodeUsage) {
    val selectorRename: Angular2SelectorRename = reference.selectorRename

    init {
      isDynamicUsage = false
    }
  }

  private companion object {
    /** The answer of the user: true renames the selector. */
    val RENAME_SELECTOR_KEY: Key<Boolean> = Key.create("angular.rename.selector")
  }
}
