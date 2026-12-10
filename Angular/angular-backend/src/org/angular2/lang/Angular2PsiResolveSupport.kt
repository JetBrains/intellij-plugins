// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.lang

import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.lang.javascript.psi.resolve.JSEvaluateContext
import com.intellij.lang.javascript.psi.resolve.JSTypeProcessor
import com.intellij.openapi.components.service
import com.intellij.psi.PsiElement
import com.intellij.psi.search.SearchScope
import org.angular2.lang.expr.psi.Angular2TemplateBindings
import org.angular2.lang.expr.psi.impl.Angular2BlockParameterVariableImpl
import org.angular2.lang.expr.psi.impl.Angular2PipeExpressionImpl
import org.angular2.lang.html.psi.impl.Angular2HtmlAttrVariableImpl
import org.jetbrains.annotations.ApiStatus

/**
 * The resolve that the Angular PSI asks for.
 *
 * The Angular PSI loads on the frontend and on the backend. The Angular model loads only on the backend.
 * The default implementation resolves nothing, so the PSI works without the model.
 * The backend overrides the service.
 */
@ApiStatus.Internal
interface Angular2PsiResolveSupport {

  /** Finds the class of the component that has [templateContext] in its template. */
  fun findComponentClass(templateContext: PsiElement): TypeScriptClass?

  /**
   * Evaluates the type of the pipe call [pipeExpression] and gives it to [typeProcessor].
   * Returns `false` to stop the evaluation, as [com.intellij.lang.javascript.psi.JSEvaluableElement.evaluate] does.
   */
  fun evaluatePipeType(pipeExpression: Angular2PipeExpressionImpl, evaluateContext: JSEvaluateContext, typeProcessor: JSTypeProcessor): Boolean

  /** Tells whether [element] is the `transform` method of a pipe class. */
  fun isPipeTransformMethod(element: PsiElement): Boolean

  /** Tells whether the Angular compiler option `strictTemplates` applies to [context]. */
  fun isStrictTemplates(context: PsiElement): Boolean

  /** Gives the type of the template context of the template bindings [bindings]. */
  fun getTemplateBindingsContextType(bindings: Angular2TemplateBindings): JSType?

  /** Gives the type of the directive input that the key [key] of the template bindings [bindings] binds. */
  fun getTemplateBindingKeyType(bindings: Angular2TemplateBindings, key: String): JSType?

  /** Gives the type of the variable [variable] that a block parameter declares. */
  fun getBlockVariableType(variable: Angular2BlockParameterVariableImpl): JSType?

  /** Gives the type of the template reference variable or the `let-` variable [variable]. */
  fun getAttrVariableType(variable: Angular2HtmlAttrVariableImpl): JSType?

  /** Gives the use scope of the template reference variable or the `let-` variable [variable]. */
  fun getAttrVariableUseScope(variable: Angular2HtmlAttrVariableImpl): SearchScope?

  companion object {
    @JvmStatic
    fun getInstance(): Angular2PsiResolveSupport = service()
  }
}

internal class Angular2DefaultPsiResolveSupport : Angular2PsiResolveSupport {
  override fun findComponentClass(templateContext: PsiElement): TypeScriptClass? = null

  override fun evaluatePipeType(pipeExpression: Angular2PipeExpressionImpl, evaluateContext: JSEvaluateContext, typeProcessor: JSTypeProcessor): Boolean = true

  override fun isPipeTransformMethod(element: PsiElement): Boolean = false

  override fun isStrictTemplates(context: PsiElement): Boolean = false

  override fun getTemplateBindingsContextType(bindings: Angular2TemplateBindings): JSType? = null

  override fun getTemplateBindingKeyType(bindings: Angular2TemplateBindings, key: String): JSType? = null

  override fun getBlockVariableType(variable: Angular2BlockParameterVariableImpl): JSType? = null

  override fun getAttrVariableType(variable: Angular2HtmlAttrVariableImpl): JSType? = null

  override fun getAttrVariableUseScope(variable: Angular2HtmlAttrVariableImpl): SearchScope? = null
}
