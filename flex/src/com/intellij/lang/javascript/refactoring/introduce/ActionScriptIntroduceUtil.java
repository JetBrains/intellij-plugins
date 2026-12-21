// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.refactoring.introduce;

import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.JSBlockStatement;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSIfStatement;
import com.intellij.lang.javascript.psi.JSLabeledStatement;
import com.intellij.lang.javascript.psi.JSLoopStatement;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSSourceElement;
import com.intellij.lang.javascript.psi.JSTryStatement;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSTypeUtils;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.JSVariableDeclaringScope;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSGenericSignature;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSPackage;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSAnyType;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.lang.javascript.validation.fixes.ActionScriptBaseCreateFix;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlAttributeValue;
import com.intellij.psi.xml.XmlFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The ActionScript rules that the "Introduce Variable" and the "Introduce Field" handlers share.
 */
public final class ActionScriptIntroduceUtil {
  private ActionScriptIntroduceUtil() {
  }

  /**
   * Checks the ActionScript references that a variable or a field cannot hold:
   * a type in a generic signature, a reference in an import, a class without a qualifier, and a package.
   */
  public static boolean isInvalidReference(@NotNull JSExpression expression) {
    if (!(expression instanceof JSReferenceExpression reference)) return false;
    PsiElement parent = reference.getParent();
    if (parent instanceof JSGenericSignature || parent instanceof JSImportStatement) return true;
    PsiElement resolved = reference.resolve();
    return reference.getQualifier() == null && resolved instanceof JSClass || resolved instanceof JSPackage;
  }

  /**
   * Gets the type of the introduced declaration, and imports it.
   *
   * @param settingsType the type that the user selected, or null to evaluate the type of the expression
   */
  public static @Nullable String evaluateType(@NotNull Pair<JSExpression, TextRange> expressionDescriptor, @Nullable String settingsType) {
    JSExpression expression = expressionDescriptor.first;
    String type = settingsType;
    if (type == null) {
      JSType jsType = JSResolveUtil.getExpressionJSType(expression);
      boolean useContextualType = jsType == null ||
                                  expression instanceof JSReferenceExpression &&
                                  (jsType instanceof JSAnyType || JSTypeUtils.isNullOrUndefinedType(jsType));
      type = useContextualType
             ? ActionScriptBaseCreateFix.guessTypeForExpression(expression, expression, false)
             : jsType.getTypeText(JSType.TypeTextFormat.CODE);
      type = ImportUtils.importAndShortenReference(type, expression, false, false).first;
      type = JSResolveUtil.getQualifiedTypeName(type);
      if (type == null) {
        type = JSCommonTypeNames.ANY_TYPE;
      }
    }
    if (!JSIntroducedExpressionUtil.isIntroducingPartOfExpression(expressionDescriptor)) {
      type = ImportUtils.importAndShortenReference(type, expression, true, true).first;
    }
    return type;
  }

  /**
   * Finds the statement before which a declaration for all {@code expressions} goes.
   */
  public static @Nullable JSSourceElement getAnchorToInsert(JSExpression @NotNull [] expressions) {
    JSElement place = expressions[0];
    next:
    while (true) {
      PsiElement statementAnchor = findStatementAnchor(place);
      if (statementAnchor == null) return null;
      JSSourceElement statement = statementAnchor instanceof JSSourceElement && !(statementAnchor instanceof JSExpression)
                                  ? (JSSourceElement)statementAnchor
                                  : JSUtils.findSourceAnchor(statementAnchor, true);
      if (statement == null) return null;

      PsiElement parent = statement.getParent();
      for (JSExpression expression : expressions) {
        if (!PsiTreeUtil.isAncestor(parent, expression, true) || isOtherIfBranch(parent, expression, place)) {
          place = statement;
          continue next;
        }
      }
      return statement;
    }
  }

  /**
   * The ActionScript variant of {@link JSUtils#findStatementAnchor(PsiElement, boolean)} with the source anchor.
   * A class member is a valid anchor, and a package statement is not.
   */
  private static @Nullable PsiElement findStatementAnchor(@NotNull PsiElement place) {
    JSSourceElement anchor = JSUtils.findSourceAnchor(place, true);
    if (anchor instanceof JSPackageStatement) return null;
    if (anchor instanceof JSVarStatement && anchor.getParent() instanceof JSVariableDeclaringScope) {
      anchor = (JSSourceElement)anchor.getParent();
    }
    if (anchor instanceof JSBlockStatement) {
      PsiElement blockParent = anchor.getParent();
      if (blockParent instanceof JSLoopStatement || blockParent instanceof JSIfStatement || blockParent instanceof JSTryStatement) {
        anchor = (JSSourceElement)blockParent;
      }
    }
    if (anchor instanceof JSLoopStatement && anchor.getParent() instanceof JSLabeledStatement) {
      anchor = (JSSourceElement)anchor.getParent();
    }
    PsiFile file = place.getContainingFile();
    if (file instanceof XmlFile && PsiTreeUtil.getParentOfType(place, XmlAttributeValue.class) != null) {
      PsiElement scriptTagAnchor = JSUtils.findScriptTagContent((XmlFile)file);
      if (scriptTagAnchor != null) {
        return scriptTagAnchor;
      }
    }
    return anchor;
  }

  private static boolean isOtherIfBranch(PsiElement parent, JSExpression expression, JSElement place) {
    if (parent instanceof JSIfStatement ifStatement) {
      PsiElement thenBranch = ifStatement.getThenBranch();
      PsiElement elseBranch = ifStatement.getElseBranch();
      if (PsiTreeUtil.isAncestor(thenBranch, expression, false) && PsiTreeUtil.isAncestor(elseBranch, place, false)) return true;
      if (PsiTreeUtil.isAncestor(elseBranch, expression, false) && PsiTreeUtil.isAncestor(thenBranch, place, false)) return true;
    }
    return false;
  }
}
