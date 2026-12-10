// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.blocks

import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.psi.PsiElement
import com.intellij.psi.util.endOffset
import com.intellij.psi.util.parentOfType
import com.intellij.psi.util.startOffset
import org.angular2.codeInsight.template.getTemplateElementsScopeFor
import org.angular2.lang.expr.psi.Angular2Action
import org.angular2.lang.expr.psi.Angular2EmbeddedExpression
import org.angular2.lang.expr.psi.impl.Angular2BlockParameterVariableImpl

fun isLetReferenceBeforeDeclaration(ref: JSReferenceExpression, declaration: PsiElement): Boolean =
  isLetDeclarationVariable(declaration)
  && declaration is Angular2BlockParameterVariableImpl
  && declaration.endOffset >= ref.startOffset
  && ref.parentOfType<Angular2EmbeddedExpression>() !is Angular2Action
  && getTemplateElementsScopeFor(ref) == getTemplateElementsScopeFor(declaration)
