// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.lang.expr.psi.impl

import com.intellij.lang.javascript.psi.JSArgumentList
import com.intellij.lang.javascript.psi.JSCallLikeExpressionCommon
import com.intellij.lang.javascript.psi.JSElementVisitor
import com.intellij.lang.javascript.psi.JSEvaluableElement
import com.intellij.lang.javascript.psi.JSExpression
import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.lang.javascript.psi.impl.JSExpressionImpl
import com.intellij.lang.javascript.psi.resolve.JSEvaluateContext
import com.intellij.lang.javascript.psi.resolve.JSTypeProcessor
import com.intellij.lang.javascript.psi.stubs.JSElementIndexingData
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.tree.IElementType
import org.angular2.lang.Angular2PsiResolveSupport
import org.angular2.lang.expr.parser.Angular2ElementTypes
import org.angular2.lang.expr.psi.Angular2ElementVisitor
import org.angular2.lang.expr.psi.Angular2PipeExpression
import org.angular2.lang.expr.psi.Angular2PipeLeftSideArgument

class Angular2PipeExpressionImpl(elementType: IElementType?)
  : JSExpressionImpl(elementType), Angular2PipeExpression, JSCallLikeExpressionCommon, JSEvaluableElement {
  override fun accept(visitor: PsiElementVisitor) {
    when (visitor) {
      is Angular2ElementVisitor -> visitor.visitAngular2PipeExpression(this)
      is JSElementVisitor -> visitor.visitJSCallExpression(this)
      else -> super.accept(visitor)
    }
  }

  override fun getIndexingData(): JSElementIndexingData? {
    return null
  }

  override fun getName(): String? {
    return nameReference?.referenceName
  }

  override fun getMethodExpression(): JSExpression? {
    return nameReference
  }

  override fun getStubSafeMethodExpression(): JSExpression? {
    return null
  }

  override fun getArgumentList(): JSArgumentList {
    return leftSideArgument
  }

  private val leftSideArgument: Angular2PipeLeftSideArgument
    get() {
      val node = findChildByType(Angular2ElementTypes.PIPE_LEFT_SIDE_ARGUMENT)!!
      return node.getPsi(Angular2PipeLeftSideArgument::class.java)
    }

  override fun isRequireCall(): Boolean {
    return false
  }

  override fun isDefineCall(): Boolean {
    return false
  }

  override fun isElvis(): Boolean {
    return false
  }

  private val nameReference: JSReferenceExpression?
    get() = findPsiChildByType(Angular2ElementTypes.PIPE_REFERENCE_EXPRESSION) as JSReferenceExpression?

  override fun evaluate(evaluateContext: JSEvaluateContext, typeProcessor: JSTypeProcessor): Boolean =
    Angular2PsiResolveSupport.getInstance().evaluatePipeType(this, evaluateContext, typeProcessor)
}