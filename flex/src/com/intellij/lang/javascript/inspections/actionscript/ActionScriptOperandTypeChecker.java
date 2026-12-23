// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.codeInspection.InspectionProfileEntry;
import com.intellij.codeInspection.LocalInspectionTool;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.inspections.JSCheckFunctionSignaturesInspection;
import com.intellij.lang.javascript.inspections.JSIncompatibleTypesComparisonInspection;
import com.intellij.lang.javascript.inspections.JSValidateTypesInspection;
import com.intellij.lang.javascript.psi.JSArrayLiteralExpression;
import com.intellij.lang.javascript.psi.JSBinaryExpression;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSConditionalExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSParenthesizedExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSTypeUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSImportHandlingUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSContext;
import com.intellij.lang.javascript.psi.types.JSNamedType;
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory;
import com.intellij.lang.javascript.validation.JSAnnotatorProblemReporter;
import com.intellij.lang.javascript.validation.JSProblemReporter;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveResult;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Checks the types of the operands, the conditional branches, the vector literal elements and the call targets of ActionScript.
 * It reports each problem under the JavaScript inspection of the same kind, so the profile and the suppressions of that inspection apply.
 */
final class ActionScriptOperandTypeChecker {
  private static final String IMPLICIT_COERCION_KEY = "javascript.expression.type.implicitly.coerced.to.unrelated.type";

  private final @NotNull JSAnnotatorProblemReporter myReporter;

  ActionScriptOperandTypeChecker(@NotNull JSAnnotatorProblemReporter reporter) {
    myReporter = reporter;
  }

  void checkBinaryExpression(@NotNull JSBinaryExpression node) {
    IElementType sign = node.getOperationSign();
    JSExpression lOperand = node.getLOperand();
    JSExpression rOperand = node.getROperand();
    if (sign == null || lOperand == null || rOperand == null) return;

    if (JSTokenTypes.MULTIPLICATIVE_OPERATIONS.contains(sign) ||
        JSTokenTypes.SHIFT_OPERATIONS.contains(sign) ||
        sign == JSTokenTypes.MINUS) {
      checkIsNumber(lOperand);
      checkIsNumber(rOperand);
    }
    else if (JSTokenTypes.EQUALITY_OPERATIONS.contains(sign)) {
      JSType lType = JSResolveUtil.getExpressionJSType(lOperand);
      JSType rType = JSResolveUtil.getExpressionJSType(rOperand);
      if (lType != null && rType != null && ActionScriptTypeChecker.checkIfNullIsAssignedToNumeric(rOperand, lType, rType)) {
        createTypeChecker(JSIncompatibleTypesComparisonInspection.class).registerProblem(
          rOperand,
          JavaScriptBundle.message(IMPLICIT_COERCION_KEY,
                                   lType.getTypeText(JSType.TypeTextFormat.PRESENTABLE),
                                   rType.getTypeText(JSType.TypeTextFormat.PRESENTABLE)),
          ProblemHighlightType.GENERIC_ERROR);
      }
    }
  }

  void checkUnaryOperand(@Nullable IElementType sign, @Nullable JSExpression operand) {
    if (operand != null &&
        (sign == JSTokenTypes.PLUSPLUS || sign == JSTokenTypes.MINUSMINUS || sign == JSTokenTypes.PLUS || sign == JSTokenTypes.MINUS)) {
      checkIsNumber(operand);
    }
  }

  void checkConditionalExpression(@NotNull JSConditionalExpression node) {
    JSExpression thenBranch = node.getThenBranch();
    JSExpression elseBranch = node.getElseBranch();
    if (thenBranch == null || elseBranch == null) return;

    JSType expectedType = JSDialectSpecificHandlersFactory.findExpectedType(node);
    // string = "" + (condition ? object1 : object2)
    if (expectedType == null || JSNamedType.isNamedTypeWithName(expectedType, "String") && isInStringConcatenation(node)) return;

    checkImplicitCoercion(elseBranch, expectedType);
    checkImplicitCoercion(thenBranch, expectedType);
  }

  private static boolean isInStringConcatenation(@NotNull JSConditionalExpression node) {
    PsiElement parent = node.getParent();
    while (parent instanceof JSParenthesizedExpression) parent = parent.getParent();

    if (parent instanceof JSConditionalExpression conditional) return isInStringConcatenation(conditional);
    return parent instanceof JSBinaryExpression binary &&
           binary.getOperationSign() == JSTokenTypes.PLUS &&
           "String".equals(ActionScriptResolveUtil.getQualifiedExpressionType(binary.getLOperand(), node.getContainingFile()));
  }

  void checkCallExpression(@NotNull JSCallExpression node) {
    JSExpression methodExpression = node.getMethodExpression();
    if (methodExpression instanceof JSArrayLiteralExpression arrayLiteral && node instanceof JSNewExpression newExpression) {
      checkVectorLiteral(newExpression, arrayLiteral);
    }
    else if (methodExpression instanceof JSReferenceExpression reference) {
      ActionScriptFunctionSignatureChecker checker =
        new ActionScriptFunctionSignatureChecker(createTypeChecker(JSValidateTypesInspection.class));
      for (ResolveResult result : reference.multiResolve(false)) {
        PsiElement element = result.getElement();
        if (element != null &&
            !checker.processMethodExpressionResolveResult(node, reference, element, JSTypeUtils.getTypeOfElement(element))) {
          return;
        }
      }
    }
  }

  private void checkVectorLiteral(@NotNull JSNewExpression node, @NotNull JSArrayLiteralExpression arrayLiteral) {
    PsiElement elementType = ActionScriptResolveUtil.getArrayInitializingType(node);
    if (elementType == null) return;
    String typeName = JSImportHandlingUtil.resolveTypeName(elementType.getText(), node);
    ActionScriptTypeChecker checker = createTypeChecker(JSCheckFunctionSignaturesInspection.class);
    for (JSExpression element : arrayLiteral.getExpressions()) {
      if (element == null) continue;
      ActionScriptTypeChecker.checkExpressionIsAssignableToType(checker, element, typeName,
                                                                "javascript.vector.literal.element.type.mismatch", true);
    }
  }

  private void checkIsNumber(@NotNull JSExpression expression) {
    checkImplicitCoercion(expression, JSNamedType.createType(JSCommonTypeNames.NUMBER_CLASS_NAME,
                                                             JSTypeSourceFactory.createTypeSource(expression, true),
                                                             JSContext.INSTANCE));
  }

  private void checkImplicitCoercion(@NotNull JSExpression expression, @NotNull JSType expectedType) {
    createTypeChecker(JSValidateTypesInspection.class)
      .checkExpressionIsAssignableToTypeAndReportError(expression, expectedType, IMPLICIT_COERCION_KEY, null, false);
  }

  private @NotNull ActionScriptTypeChecker createTypeChecker(@NotNull Class<? extends LocalInspectionTool> inspection) {
    String inspectionId = InspectionProfileEntry.getShortName(inspection.getSimpleName());
    return new ActionScriptTypeChecker((JSProblemReporter<Void>)(place, rangeWithinElement, message, highlightType, fixes) -> {
      TextRange range = rangeWithinElement == null ? null : rangeWithinElement.shiftRight(place.getTextRange().getStartOffset());
      myReporter.registerProblem(place, range, message, highlightType, inspectionId, fixes, IntentionAction.EMPTY_ARRAY);
      return null;
    });
  }
}
