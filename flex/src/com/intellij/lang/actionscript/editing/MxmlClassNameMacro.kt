// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.editing

import com.intellij.codeInsight.template.Expression
import com.intellij.codeInsight.template.ExpressionContext
import com.intellij.codeInsight.template.Result
import com.intellij.codeInsight.template.TextResult
import com.intellij.lang.javascript.DialectDetector
import com.intellij.lang.javascript.macro.JSClassNameMacro
import com.intellij.lang.javascript.macro.JSQualifiedClassNameMacro
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil

/** Replaces the JavaScript `jsClassName` macro. It also knows the class of an MXML file. */
internal class MxmlClassNameMacro : JSClassNameMacro() {
  override fun calculateResult(params: Array<Expression>, context: ExpressionContext): Result? {
    return super.calculateResult(params, context) ?: findActionScriptClass(context)?.name?.let { TextResult(it) }
  }
}

/** Replaces the JavaScript `jsQualifiedClassName` macro. It also knows the class of an MXML file. */
internal class MxmlQualifiedClassNameMacro : JSQualifiedClassNameMacro() {
  override fun calculateResult(params: Array<Expression>, context: ExpressionContext): Result? {
    return super.calculateResult(params, context) ?: findActionScriptClass(context)?.qualifiedName?.let { TextResult(it) }
  }
}

private fun findActionScriptClass(context: ExpressionContext): JSClass? {
  val element = JSClassNameMacro.findElementAtCaret(context) ?: return null
  return if (DialectDetector.isActionScript(element)) ActionScriptResolveUtil.getClassOfContext(element) else null
}
