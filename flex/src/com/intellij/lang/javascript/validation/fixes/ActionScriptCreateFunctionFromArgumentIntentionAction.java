// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.template.Expression;
import com.intellij.codeInsight.template.Template;
import com.intellij.codeInsight.template.impl.ConstantNode;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSThisExpression;
import com.intellij.lang.javascript.validation.JSAnnotatingVisitor;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * Creates an ActionScript function from a reference that is an argument of a call, for example an event handler.
 */
public final class ActionScriptCreateFunctionFromArgumentIntentionAction extends ActionScriptCreateFunctionIntentionAction {
  public ActionScriptCreateFunctionFromArgumentIntentionAction(String referencedName, JSExpression qualifier) {
    super(referencedName, !(qualifier == null || qualifier instanceof JSThisExpression));
  }

  @Override
  protected void addParameters(Template template, JSReferenceExpression referenceExpression, @NotNull PsiElement anchorParent) {
    JSExpression method = ((JSCallExpression)referenceExpression.getParent().getParent()).getMethodExpression();
    if (method instanceof JSReferenceExpression && "bindSetter".equals(((JSReferenceExpression)method).getReferencedName())) {
      Expression expression = new ConstantNode("value");
      template.addVariable("value", expression, expression, false);
      template.addTextSegment(":int");
    }
  }

  @Override
  protected void addReturnType(Template template, JSReferenceExpression referenceExpression, @NotNull PsiElement anchorParent) {
    template.addTextSegment(JSAnnotatingVisitor.VOID_TYPE_NAME);
  }
}
