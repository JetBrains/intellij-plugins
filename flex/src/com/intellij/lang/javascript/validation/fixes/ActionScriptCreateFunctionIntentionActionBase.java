// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.template.Template;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.PropertyKey;

/**
 * The base of the ActionScript fixes that create a function: a method, an accessor or an event handler.
 */
public abstract class ActionScriptCreateFunctionIntentionActionBase extends ActionScriptBaseCreateFix {
  private final String myName;
  private final String myIntentionNameKey;

  public ActionScriptCreateFunctionIntentionActionBase(String name, @PropertyKey(resourceBundle = JavaScriptBundle.BUNDLE) String nameKey) {
    myName = name;
    myIntentionNameKey = nameKey;
  }

  @Override
  public @NotNull String getName() {
    return JavaScriptBundle.message(myIntentionNameKey, myName);
  }

  @Override
  public @NotNull String getFamilyName() {
    return JavaScriptBundle.message("javascript.create.function.intention.family");
  }

  @Override
  protected void buildTemplate(Template template,
                               JSReferenceExpression referenceExpression,
                               boolean staticContext,
                               @NotNull PsiElement anchorParent) {
    String referencedName = referenceExpression == null ? myName : referenceExpression.getReferencedName();
    PsiElement clazz = findClass(anchorParent);
    if (referenceExpression != null && clazz instanceof JSClass) {
      addAccessModifier(template, referenceExpression, staticContext, (JSClass)clazz);
    }
    writeFunctionAndName(template, referencedName, anchorParent, clazz, referenceExpression);
    template.addTextSegment("(");

    if (referenceExpression != null) {
      addParameters(template, referenceExpression, anchorParent);
    }

    template.addTextSegment(")");

    if (referenceExpression != null && !(referenceExpression.getParent() instanceof JSNewExpression)) {
      template.addTextSegment(":");
      addReturnType(template, referenceExpression, anchorParent);
    }

    if (clazz == null || clazz instanceof JSClass && !((JSClass)clazz).isInterface()) {
      template.addTextSegment(" {");
      if (referenceExpression != null) {
        addBody(template, referenceExpression, anchorParent);
      }
      else {
        template.addEndVariable();
      }
      template.addTextSegment("}");
    }
    else {
      addSemicolonSegment(template, anchorParent);
      template.addEndVariable();
    }
  }

  protected void writeFunctionAndName(Template template,
                                      String referencedName,
                                      @NotNull PsiElement anchorParent, @Nullable PsiElement clazz,
                                      JSReferenceExpression referenceExpression) {
    template.addTextSegment("function ");
    template.addTextSegment(referencedName);
  }

  protected abstract void addParameters(Template template, JSReferenceExpression refExpr, @NotNull PsiElement anchorParent);

  protected abstract void addReturnType(Template template, JSReferenceExpression referenceExpression, @NotNull PsiElement anchorParent);

  protected abstract void addBody(Template template, JSReferenceExpression refExpr, @NotNull PsiElement anchorParent);
}
