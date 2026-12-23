// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.intentions

import com.intellij.codeInsight.daemon.impl.IntentionActionFilter
import com.intellij.codeInsight.generation.MemberChooserObject
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.codeInsight.intention.IntentionActionDelegate
import com.intellij.lang.javascript.JavaScriptBundle
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector
import com.intellij.lang.javascript.flex.FlexSupportLoader
import com.intellij.lang.javascript.formatter.JSFormatterUtil
import com.intellij.lang.javascript.generation.ActionScriptGenerateAccessorHandler
import com.intellij.lang.javascript.generation.JSGetterSetterGenerationMode
import com.intellij.lang.javascript.generation.JSNamedElementNode
import com.intellij.lang.javascript.psi.JSFile
import com.intellij.lang.javascript.psi.JSFunction
import com.intellij.lang.javascript.psi.JSVariable
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile

/**
 * Creates the accessors of a field of a class or of an MXML script.
 */
abstract class ActionScriptCreateAccessorIntentionBase internal constructor(
  private val mode: JSGetterSetterGenerationMode,
  private val messageKey: String,
) : JSCreateAccessorIntentionBase() {
  override fun getMessageKey(): String = messageKey

  override fun getGenerationMode(): JSGetterSetterGenerationMode = mode

  override fun isAvailable(project: Project, editor: Editor?, element: PsiElement): Boolean {
    val field = findField(element) ?: return false
    val jsClass = ActionScriptResolveUtil.getMemberContainingClass(field) ?: return false
    val name = field.name
    if (name.isNullOrEmpty() || field.isConst || JSPsiImplUtils.hasModifier(field, JSAttributeList.ModifierType.OVERRIDE)) return false

    val accessorName = JSFormatterUtil.transformVarNameToAccessorName(name, field) ?: return false
    text = JavaScriptBundle.message(messageKey, name)
    return isAvailableFor(jsClass, accessorName)
  }

  override fun isAvailableFor(jsClass: JSClass, accessorName: String): Boolean = when (mode) {
    JSGetterSetterGenerationMode.Getter -> !hasGetter(jsClass, accessorName)
    JSGetterSetterGenerationMode.Setter -> !hasSetter(jsClass, accessorName)
    JSGetterSetterGenerationMode.GetterAndSetter -> !hasGetter(jsClass, accessorName) && !hasSetter(jsClass, accessorName)
  }

  override fun invoke(project: Project, editor: Editor, element: PsiElement) {
    val field = findField(element) ?: return
    val jsClass = ActionScriptResolveUtil.getMemberContainingClass(field) ?: return
    val node = object : JSNamedElementNode(field) {
      // the default implementation does not find an MXML class
      override fun getParentNodeDelegate(): MemberChooserObject = JSNamedElementNode(jsClass)
    }
    ActionScriptGenerateAccessorHandler.forNode(mode, Ref.create(node)).invoke(project, editor, element.containingFile)
  }

  private fun hasGetter(jsClass: JSClass, name: String): Boolean =
    jsClass.findFunctionByNameAndKind(name, JSFunction.FunctionKind.GETTER) != null

  private fun hasSetter(jsClass: JSClass, name: String): Boolean =
    jsClass.findFunctionByNameAndKind(name, JSFunction.FunctionKind.SETTER) != null
}

private fun findField(element: PsiElement): JSVariable? {
  if (!ActionScriptDialectDetector.isActionScript(element)) return null
  val variable = JavaScriptIntention.findParentVariable(element, JSVariable::class.java) ?: return null
  val statement = variable.statement ?: return null
  val parent = statement.parent
  return variable.takeIf { statement.variables.size == 1 && (parent is JSClass || parent is JSFile) }
}

/**
 * Hides the JavaScript accessor intentions in ActionScript, because they have the same text and generate JavaScript code.
 */
internal class ActionScriptAccessorIntentionFilter : IntentionActionFilter {
  override fun accept(intentionAction: IntentionAction, psiFile: PsiFile?): Boolean {
    val action = IntentionActionDelegate.unwrap(intentionAction)
    if (action !is JSCreateAccessorIntentionBase || action is ActionScriptCreateAccessorIntentionBase) return true
    return psiFile == null || !ActionScriptDialectDetector.isActionScript(psiFile) && !FlexSupportLoader.isMxmlOrFxgFile(psiFile)
  }
}
