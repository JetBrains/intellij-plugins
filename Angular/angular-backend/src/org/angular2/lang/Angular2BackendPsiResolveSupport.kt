// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.lang

import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.lang.javascript.psi.resolve.JSEvaluateContext
import com.intellij.lang.javascript.psi.resolve.JSTypeProcessor
import com.intellij.lang.javascript.psi.types.JSPsiBasedTypeOfType
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory
import com.intellij.lang.javascript.psi.types.evaluable.JSApplyCallType
import com.intellij.lang.javascript.psi.types.evaluable.JSQualifiedReferenceType
import com.intellij.psi.PsiElement
import com.intellij.psi.search.SearchScope
import org.angular2.codeInsight.Angular2DeclarationsScope
import org.angular2.codeInsight.config.Angular2Compiler
import org.angular2.entities.Angular2EntitiesProvider
import org.angular2.entities.source.Angular2SourceUtil
import org.angular2.lang.expr.psi.Angular2TemplateBindings
import org.angular2.lang.expr.psi.impl.Angular2BlockParameterVariableImpl
import org.angular2.lang.expr.psi.impl.Angular2PipeExpressionImpl
import org.angular2.lang.html.psi.Angular2HtmlAttrVariable
import org.angular2.lang.html.psi.impl.Angular2HtmlAttrVariableImpl
import org.angular2.lang.types.Angular2BlockVariableType
import org.angular2.lang.types.Angular2LetType
import org.angular2.lang.types.Angular2ReferenceType
import org.angular2.lang.types.Angular2TemplateBindingType
import org.angular2.lang.types.Angular2TypeUtils

internal class Angular2BackendPsiResolveSupport : Angular2PsiResolveSupport {

  override fun findComponentClass(templateContext: PsiElement): TypeScriptClass? =
    Angular2SourceUtil.findComponentClass(templateContext)

  override fun evaluatePipeType(pipeExpression: Angular2PipeExpressionImpl, evaluateContext: JSEvaluateContext, typeProcessor: JSTypeProcessor): Boolean {
    val methodExpression = pipeExpression.methodExpression
    val name = pipeExpression.name
    if (methodExpression == null || name == null) return true
    val scope = Angular2DeclarationsScope(methodExpression)
    val pipe = Angular2EntitiesProvider.findPipes(pipeExpression.project, name).find { scope.contains(it) }
               ?: return true
    val jsClass = pipe.entityJsType ?: return true
    val typeSource = JSTypeSourceFactory.createTypeSource(pipeExpression, true)
    val instanceMethod = JSQualifiedReferenceType(Angular2EntitiesProvider.TRANSFORM_METHOD, jsClass, typeSource)
    val factory = JSPsiBasedTypeOfType.getArgumentTypeFactory(evaluateContext.isContextualOverloadEvaluation)
    val type = JSApplyCallType(instanceMethod, pipeExpression.getArgumentTypes(factory), typeSource)
    typeProcessor.process(type, evaluateContext)
    return true
  }

  override fun isPipeTransformMethod(element: PsiElement): Boolean =
    Angular2EntitiesProvider.isPipeTransformMethod(element)

  override fun isStrictTemplates(context: PsiElement): Boolean =
    Angular2Compiler.isStrictTemplates(context)

  override fun getTemplateBindingsContextType(bindings: Angular2TemplateBindings): JSType? =
    Angular2TypeUtils.getTemplateBindingsContextType(bindings)

  override fun getTemplateBindingKeyType(bindings: Angular2TemplateBindings, key: String): JSType =
    Angular2TemplateBindingType(bindings, key)

  override fun getBlockVariableType(variable: Angular2BlockParameterVariableImpl): JSType =
    Angular2BlockVariableType(variable)

  override fun getAttrVariableType(variable: Angular2HtmlAttrVariableImpl): JSType =
    when (variable.kind) {
      Angular2HtmlAttrVariable.Kind.REFERENCE -> Angular2ReferenceType(variable)
      Angular2HtmlAttrVariable.Kind.LET -> Angular2LetType(variable)
    }

  override fun getAttrVariableUseScope(variable: Angular2HtmlAttrVariableImpl): SearchScope =
    when (variable.kind) {
      Angular2HtmlAttrVariable.Kind.REFERENCE -> Angular2ReferenceType.getUseScope(variable)
      Angular2HtmlAttrVariable.Kind.LET -> Angular2LetType.getUseScope(variable)
    }
}
