// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes

import com.intellij.codeInsight.intention.preview.IntentionPreviewUtils
import com.intellij.codeInspection.LocalQuickFixAndIntentionActionOnPsiElement
import com.intellij.ide.DataManager
import com.intellij.lang.javascript.JavaScriptBundle
import com.intellij.lang.javascript.psi.JSExpression
import com.intellij.lang.javascript.psi.JSFunction
import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.lang.javascript.psi.JSTypeUtils
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil
import com.intellij.lang.javascript.refactoring.introduceParameter.JSIntroduceParameterHandler
import com.intellij.lang.javascript.refactoring.introduceParameter.JSIntroduceParameterSettings
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.application.readAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Pair
import com.intellij.openapi.util.TextRange
import com.intellij.platform.ide.progress.runWithModalProgressBlocking
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.createSmartPointer
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.Processor

/**
 * Creates an ActionScript parameter with the guessed type from its usage.
 */
class ActionScriptCreateParameterIntentionAction(
  referenceExpression: JSReferenceExpression?,
  private val myReferencedName: String,
) : LocalQuickFixAndIntentionActionOnPsiElement(
  referenceExpression) {

  override fun getText(): String {
    return JavaScriptBundle.message("javascript.fix.create.parameter", myReferencedName)
  }

  override fun getFamilyName(): String {
    return JavaScriptBundle.message("javascript.create.variable.intention.family")
  }

  override fun invoke(
    project: Project,
    psiFile: PsiFile,
    editor: Editor?,
    startElement: PsiElement,
    endElement: PsiElement,
  ) {
    val node = startElement as JSReferenceExpression
    val function = getJSFunction(node) ?: return

    val functionPtr = function.createSmartPointer()
    val nodePtr = node.createSmartPointer()


    if (IntentionPreviewUtils.isPreviewElement(function)) {
      invoke(project, psiFile, editor, functionPtr.element ?: return, nodePtr.element ?: return, false)
    }
    else {
      val hasUsages = runWithModalProgressBlocking(project, JavaScriptBundle.message("progress.title.find.usages")) {
        readAction {
          hasUsages(functionPtr.element ?: return@readAction false)
        }
      }
      WriteAction.run<RuntimeException> {
        invoke(project, psiFile, editor, functionPtr.element ?: return@run, nodePtr.element ?: return@run, hasUsages)
      }
    }
  }

  private fun invoke(
    project: Project,
    file: PsiFile,
    editor: Editor?,
    function: JSFunction,
    node: JSReferenceExpression,
    hasUsages: Boolean,
  ) {
    val parameterInserter = JSParameterInserter.build(function) ?: return
    val type: String? = ActionScriptBaseCreateFix.guessTypeForExpression(node, file, false)

    if (hasUsages && !IntentionPreviewUtils.isPreviewElement(function) && editor != null) {
      val textRange = node.getTextRange()
      editor.getSelectionModel().setSelection(textRange.startOffset, textRange.endOffset)
      val finalType = type
      object : JSIntroduceParameterHandler() {
        // the in-place introducer ignores the settings of this fix
        override fun isInplaceIntroduce(editor: Editor?, scope: PsiElement?, file: PsiFile?): Boolean = false

        override fun getSettings(
          project: Project?,
          editor: Editor?,
          expressionDescriptor: Pair<JSExpression?, TextRange?>,
          occurrences: Array<JSExpression?>,
          scope: PsiElement?,
        ): JSIntroduceParameterSettings? {
          return if (ApplicationManager.getApplication().isUnitTestMode())
            object : JSIntroduceParameterSettings.Base(expressionDescriptor) {
              override fun addOptionalParameter(): Boolean = parameterInserter.mustBeOptional()
              override fun getInitialValue(): String = JSTypeUtils.defaultValueOfType(finalType)
              override fun isReplaceAllOccurrences(): Boolean = true
              override fun getVariableName(): String? = node.getReferencedName()
              override fun getVariableType(): String? = finalType
            }
          else
            super.getSettings(project, editor, expressionDescriptor, occurrences, scope)
        }
      }.invoke(project, editor, file, DataManager.getInstance().getDataContext())
      return
    }

    val typeDecoration = if (type != null) ":$type" else ""

    val mustBeOptional = parameterInserter.mustBeOptional()
    var introduced = node.getReferencedName() + typeDecoration
    if (mustBeOptional) {
      introduced += "=" + JSTypeUtils.defaultValueOfType(type)
    }

    val finalIntroduced = introduced
    val parameter = parameterInserter.doInsert(finalIntroduced, mustBeOptional, "")
    CodeStyleManager.getInstance(project).reformat(parameter.getParent())
  }

  override fun startInWriteAction(): Boolean {
    return IntentionPreviewUtils.isIntentionPreviewActive()
  }

  override fun getElementToMakeWritable(currentFile: PsiFile): PsiElement? {
    if (myStartElement != null) return myStartElement.getContainingFile()
    return currentFile
  }

  companion object {
    private fun getJSFunction(element: PsiElement?): JSFunction? {
      return PsiTreeUtil.getNonStrictParentOfType<JSFunction?>(element, JSFunction::class.java)
    }

    private fun hasUsages(function: JSFunction?): Boolean {
      if (function == null) {
        return false
      }

      val noRefsFound = ReferencesSearch.search(function)
        .forEach(Processor { JSResolveUtil.isSelfReference(it.getElement()) }
        )

      return !noRefsFound
    }
  }
}
