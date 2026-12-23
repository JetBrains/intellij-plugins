// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInspection.InspectionSuppressor;
import com.intellij.codeInspection.SuppressQuickFix;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSBinaryExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSExpressionStatement;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.impl.source.tree.LeafPsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Removes the problems of the JavaScript inspections that are wrong or not exact for ActionScript.
 */
public final class ActionScriptReplacedProblemSuppressor implements InspectionSuppressor {
  private static final String BAD_EXPRESSION_STATEMENT_TOOL_ID = "BadExpressionStatementJS";
  private static final String INCOMPATIBLE_TYPES_COMPARISON_TOOL_ID = "JSIncompatibleTypesComparison";

  @Override
  public boolean isSuppressedFor(@NotNull PsiElement element, @NotNull String toolId) {
    if (BAD_EXPRESSION_STATEMENT_TOOL_ID.equals(toolId)) return isFunctionReferenceInEventHandler(element);
    // the inspections report a token, and ActionScriptAnnotatingVisitor reports an expression
    if (!(element instanceof LeafPsiElement)) return false;
    if (ActionScriptMethodCanBeStaticChecker.TOOL_ID.equals(toolId)) return ActionScriptDialectDetector.isActionScript(element);
    return switch (toolId) {
      case ActionScriptReservedWordAnnotator.TOOL_ID -> ActionScriptDialectDetector.isActionScript(element);
      case ActionScriptDeprecation.TOOL_ID ->
        element.getParent() instanceof JSReferenceExpression reference &&
        ActionScriptDialectDetector.isActionScript(reference) &&
        ActionScriptDeprecation.find(reference) != null;
      case INCOMPATIBLE_TYPES_COMPARISON_TOOL_ID ->
        element.getParent() instanceof JSBinaryExpression binary &&
        ActionScriptDialectDetector.isActionScript(binary) &&
        (isInterface(binary.getLOperand()) || isInterface(binary.getROperand()));
      default -> false;
    };
  }

  /**
   * The value of an MXML event attribute can be the name of a function.
   */
  private static boolean isFunctionReferenceInEventHandler(@NotNull PsiElement element) {
    JSExpressionStatement statement = PsiTreeUtil.getParentOfType(element, JSExpressionStatement.class, false);
    if (statement == null ||
        !(statement.getExpression() instanceof JSReferenceExpression reference) ||
        !ActionScriptDialectDetector.isActionScript(reference)) {
      return false;
    }
    JSFunctionExpression handler = PsiTreeUtil.getParentOfType(reference, JSFunctionExpression.class);
    return handler != null && ActionScriptResolveUtil.isAnonymousEventHandler(handler) && reference.resolve() instanceof JSFunction;
  }

  /**
   * An object of any class can implement an interface, so the comparison with an interface can be true.
   */
  private static boolean isInterface(@Nullable JSExpression expression) {
    JSType type = expression != null ? JSResolveUtil.getExpressionJSType(expression) : null;
    JSClass jsClass = type != null ? type.resolveClass() : null;
    return jsClass != null && jsClass.isInterface();
  }

  @Override
  public SuppressQuickFix @NotNull [] getSuppressActions(@Nullable PsiElement element, @NotNull String toolId) {
    return SuppressQuickFix.EMPTY_ARRAY;
  }
}
