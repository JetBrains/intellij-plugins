// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.template.Template;
import com.intellij.codeInsight.template.impl.ConstantNode;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.refactoring.util.JSRefactoringUtil;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * Creates an ActionScript variable, field or constant from its usage.
 */
public class ActionScriptCreateVariableIntentionAction extends ActionScriptBaseCreateFix {
  protected final String myReferencedName;
  private final boolean myIsField;
  private final boolean myIsConstant;

  public ActionScriptCreateVariableIntentionAction(String referencedName, boolean isField, boolean isConstant) {
    myReferencedName = referencedName;
    myIsField = isField;
    myIsConstant = isConstant;
  }

  public boolean isField() {
    return myIsField;
  }

  public boolean isConstant() {
    return myIsConstant;
  }

  @Override
  public @NotNull String getName() {
    return JavaScriptBundle.message(
      myIsField ?
      myIsConstant ? "javascript.create.constant.field.intention.name" : "javascript.create.field.intention.name" :
      myIsConstant ? "javascript.create.constant.intention.name" : "javascript.create.variable.intention.name",
      myReferencedName
    );
  }

  @Override
  public @NotNull String getFamilyName() {
    return JavaScriptBundle.message("javascript.create.variable.intention.family");
  }

  @Override
  protected boolean isIntroducingVariable() {
    return true;
  }

  @Override
  protected boolean produceDeclarationInScope(PsiElement element) {
    return myIsField;
  }

  @Override
  protected void buildTemplate(final Template template,
                               final JSReferenceExpression referenceExpression,
                               boolean isStaticContext,
                               final @NotNull PsiElement anchorParent) {
    if (anchorParent instanceof JSObjectLiteralExpression) {
      String name = referenceExpression != null ? referenceExpression.getReferenceName() : myReferencedName;
      template.addTextSegment(name + ": ");
      JSType expectedType = referenceExpression != null ? JSDialectSpecificHandlersFactory.findExpectedType(referenceExpression) : null;
      template.addVariable(new ConstantNode(JSRefactoringUtil.defaultValueOfType(expectedType)), true);
      return;
    }
    PsiElement contextClass = findClass(anchorParent);
    if (contextClass instanceof JSClass && referenceExpression != null) {
      addAccessModifier(template, referenceExpression, isStaticContext, (JSClass)contextClass);
    }

    String refText = referenceExpression == null ? myReferencedName : referenceExpression.getReferenceName();
    template.addTextSegment(myIsConstant ? "const " : JSChangeUtil.getVariablePrefix(anchorParent) + " ");
    if (refText != null) {
      template.addTextSegment(refText);
    }
    template.addEndVariable();

    if (referenceExpression != null) {
      template.addTextSegment(":");
      guessTypeAndAddTemplateVariable(template, referenceExpression, anchorParent, false);
      if (myIsConstant) {
        template.addTextSegment(" = ");
        addCompletionVar(template);
      }
    }

    addSemicolonSegment(template, anchorParent);
  }
}
