// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.resolve;

import com.intellij.lang.javascript.psi.JSCallItem;
import com.intellij.lang.javascript.psi.JSCallLikeExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.resolve.JSGenericTypesEvaluator;
import com.intellij.lang.javascript.psi.resolve.JSGenericTypesEvaluator.GenericEvaluationContext;
import com.intellij.lang.javascript.psi.types.JSGenericTypeEvaluationFunction;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * ActionScript has no generic evaluation, so each method returns the type without a change.
 */
public final class ActionScriptGenericTypesEvaluator implements JSGenericTypesEvaluator {
  public static final ActionScriptGenericTypesEvaluator INSTANCE = new ActionScriptGenericTypesEvaluator();

  private ActionScriptGenericTypesEvaluator() {
  }

  @Override
  public JSType evaluateGenerics(@Nullable JSType type,
                                 @Nullable JSExpression methodExpression,
                                 @Nullable PsiElement resolvedFunction,
                                 @NotNull GenericEvaluationContext context) {
    return type;
  }

  @Override
  public @NotNull JSType evaluateGenericsFromQualifier(@NotNull JSType type,
                                                       @NotNull JSExpression qualifier,
                                                       @NotNull JSExpression methodExpression) {
    return type;
  }

  @Override
  public @NotNull JSGenericTypeEvaluationFunction getEvaluationFunction(@NotNull JSCallLikeExpression callLikeExpression,
                                                                        @NotNull PsiElement resolvedFunction,
                                                                        @NotNull GenericEvaluationContext context) {
    return JSGenericTypeEvaluationFunction.SELF;
  }

  @Override
  public JSType evaluateGenerics(@Nullable JSType type,
                                 @Nullable JSCallItem callItem,
                                 @Nullable PsiElement resolvedFunction,
                                 @NotNull GenericEvaluationContext context) {
    return type;
  }
}
