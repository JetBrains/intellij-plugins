package com.intellij.lang.javascript.flex

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.InsertionContext
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.lang.javascript.psi.JSElvisOwner
import com.intellij.openapi.components.service
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.util.application
import org.jetbrains.annotations.ApiStatus

@ApiStatus.Internal
interface ActionScriptExtensions {
  companion object {
    @JvmStatic
    fun getInstance(): ActionScriptExtensions =
      application.service<ActionScriptExtensions>()
  }

  fun calcDefaultVariants(
    expression: JSElvisOwner,
    containingFile: PsiFile,
    pushedSmartVariants: Set<String>,
    parameters: CompletionParameters,
    resultSet: CompletionResultSet,
  ): Collection<LookupElement>

  /**
   * Creates the fix of `JSMethodCanBeStaticInspection` for an ActionScript method.
   *
   * @return `null` to use the JavaScript fix
   */
  fun createMakeMethodStaticFix(): LocalQuickFix?

  /**
   * Imports the completed ActionScript [element] after the insertion of its lookup element.
   *
   * @param elementAtOffset the element at [offsetToImport] in the file of the completion
   */
  fun addImportAfterCompletion(context: InsertionContext, offsetToImport: Int, elementAtOffset: PsiElement, element: PsiElement)
}

class ActionScriptExtensionsNoOp : ActionScriptExtensions {
  override fun calcDefaultVariants(
    expression: JSElvisOwner,
    containingFile: PsiFile,
    pushedSmartVariants: Set<String>,
    parameters: CompletionParameters,
    resultSet: CompletionResultSet,
  ): Collection<LookupElement> = emptyList()

  override fun createMakeMethodStaticFix(): LocalQuickFix? = null

  override fun addImportAfterCompletion(context: InsertionContext, offsetToImport: Int, elementAtOffset: PsiElement, element: PsiElement) {
  }
}
