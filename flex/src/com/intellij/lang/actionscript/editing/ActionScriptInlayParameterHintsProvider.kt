// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.editing

import com.intellij.codeInsight.hints.HintInfo
import com.intellij.codeInsight.hints.InlayInfo
import com.intellij.lang.javascript.editing.JavaScriptInlayParameterHintsProvider
import com.intellij.lang.javascript.psi.JSNewExpression
import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.psi.PsiElement

/**
 * Shows no hints for `new Foo()` when the class has no constructor.
 * The JavaScript provider searches for an ES6 constructor in such a class, and this loads the syntax tree of the class file.
 */
internal class ActionScriptInlayParameterHintsProvider : JavaScriptInlayParameterHintsProvider() {
  override fun getHintInfo(element: PsiElement): HintInfo? =
    if (isNewExpressionWithoutConstructor(element)) null else super.getHintInfo(element)

  override fun getParameterHints(element: PsiElement): List<InlayInfo> =
    if (isNewExpressionWithoutConstructor(element)) emptyList() else super.getParameterHints(element)

  private fun isNewExpressionWithoutConstructor(element: PsiElement): Boolean =
    element is JSNewExpression && (element.methodExpression as? JSReferenceExpression)?.resolve() is JSClass
}
