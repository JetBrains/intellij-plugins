// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.template.Expression;
import com.intellij.codeInsight.template.Template;
import com.intellij.codeInsight.template.impl.ConstantNode;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider;
import com.intellij.lang.javascript.formatter.JSCodeStyleUtil;
import com.intellij.lang.javascript.names.JSNameSuggestionsUtil;
import com.intellij.lang.javascript.psi.JSArgumentList;
import com.intellij.lang.javascript.psi.JSAssignmentExpression;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSCallLikeExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSReturnStatement;
import com.intellij.lang.javascript.psi.JSSpreadExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.lang.javascript.refactoring.extractMethod.JSExtractFunctionHandler;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Creates an ActionScript function or method from its usage.
 */
public class ActionScriptCreateFunctionIntentionAction extends ActionScriptCreateFunctionIntentionActionBase {
  private final boolean myIsModuleScope;

  public ActionScriptCreateFunctionIntentionAction(String name, boolean isMethod) {
    this(name, isMethod, false);
  }

  public ActionScriptCreateFunctionIntentionAction(String name, boolean isMethod, boolean isModuleScope) {
    super(name, isMethod && !isModuleScope ? "javascript.create.method.intention.name" : "javascript.create.function.intention.name");
    myIsModuleScope = isModuleScope;
  }

  @Override
  protected void applyFix(final Project project, final PsiElement psiElement, final @NotNull PsiFile file, final @Nullable Editor editor) {
    if (psiElement == null) return;
    JSReferenceExpression referenceExpression = calculateAnchors(psiElement).first;
    if (referenceExpression != null && referenceExpression.getQualifier() != null || hasClassContext(psiElement)) {
      doApplyFix(project, psiElement, file, editor);
      return;
    }

    List<JSExtractFunctionHandler.IntroductionScope> scopes = JSExtractFunctionHandler.forContext(psiElement).findBases(psiElement, false);
    if (scopes.isEmpty()) {
      doApplyFix(project, psiElement, file, editor);
      return;
    }
    JSExtractFunctionHandler.IntroductionScope scope = chooseScope(scopes);
    JSTypeEvaluationLocationProvider.withTypeEvaluationLocation(scope.parent, () -> {
      if (scope.isClassContext()) {
        doApplyFix(project, psiElement, file, editor);
      }
      else {
        boolean placeAtScopeStart = JSCodeStyleUtil.isLocalDeclarationsAtScopeStart(psiElement);
        PsiElement anchor = JSPsiImplUtils.findLeadingCommentOrSelf(
          JSUtils.findFunctionAnchor(scope.getParent(), psiElement, placeAtScopeStart));
        doApplyFix(project, psiElement, file, editor, anchor, scope.getParent());
      }
    });
  }

  private static boolean hasClassContext(@NotNull PsiElement element) {
    if (PsiTreeUtil.getParentOfType(element, JSClass.class) != null) return true;
    PsiFile file = element.getContainingFile();
    return file instanceof JSFile && file.getContext() != null && ActionScriptResolveUtil.getXmlBackedClass((JSFile)file) != null;
  }

  private static @NotNull JSExtractFunctionHandler.IntroductionScope chooseScope(
    @NotNull List<JSExtractFunctionHandler.IntroductionScope> scopes) {
    JSExtractFunctionHandler.IntroductionScope nearestScope = scopes.get(0);
    boolean insidePackageStatement =
      PsiTreeUtil.getParentOfType(nearestScope.getParent(), JSPackageStatement.class, JSClass.class) instanceof JSPackageStatement;
    for (JSExtractFunctionHandler.IntroductionScope scope : scopes) {
      if (scope.isClassContext()) return scope;
      if (scope.isTopLevel() && !insidePackageStatement) return scope;
    }
    return nearestScope;
  }

  @Override
  protected void writeFunctionAndName(Template template,
                                      String createdMethodName,
                                      @NotNull PsiElement anchorParent,
                                      @Nullable PsiElement clazz,
                                      JSReferenceExpression referenceExpression) {
    String name = createdMethodName.substring(createdMethodName.lastIndexOf('.') + 1);
    if (anchorParent instanceof JSObjectLiteralExpression && !myIsModuleScope) {
      template.addTextSegment(name);
      template.addTextSegment(": function ");
      return;
    }
    template.addTextSegment("function ");
    template.addTextSegment(clazz != null ? name : createdMethodName);
  }

  @Override
  protected void addParameters(Template template, JSReferenceExpression methodExpression, @NotNull PsiElement anchorParent) {
    PsiElement element = methodExpression.getParent();
    if (element instanceof JSCallLikeExpression) {
      addParameters(template, ((JSCallLikeExpression)element).getArguments(), methodExpression, anchorParent);
    }
  }

  public static void addParameters(@NotNull Template template, JSExpression @NotNull [] expressions,
                                   @NotNull PsiElement callExpressionContext, PsiElement anchorParent) {
    int paramCount = expressions.length;
    Set<String> usedParameterNames = new HashSet<>();

    boolean hasSpread = false;
    for (int i = 0; i < paramCount; ++i) {
      if (hasSpread) break;
      String var;

      final JSExpression passedParameterValue = expressions[i];
      if (passedParameterValue instanceof JSReferenceExpression) {
        var = ((JSReferenceExpression)passedParameterValue).getReferenceName();
      }
      else {
        JSType valueType = JSResolveUtil.getExpressionJSType(passedParameterValue);
        var = valueType != null && "Class".equals(valueType.getTypeText(JSType.TypeTextFormat.CODE))
              ? "cls"
              : JSNameSuggestionsUtil.generateVariableNameFromExpression(passedParameterValue, callExpressionContext);
      }

      if (var == null || var.isEmpty()) {
        var = "param" + (i != 0 ? Integer.toString(i + 1) : "");
      }
      else {
        String baseName = var;
        int j = 2;
        while (usedParameterNames.contains(var)) {
          var = baseName + j;
          ++j;
        }
        usedParameterNames.add(var);
      }

      String typeName;
      if (passedParameterValue instanceof JSSpreadExpression) {
        hasSpread = true;
        typeName = null;
        boolean eraseType = false;
        for (int j = i + 1; j < paramCount; j++) {
          if (expressions[j] instanceof JSSpreadExpression) {
            eraseType = true;
            break;
          }
        }
        if (!eraseType) {
          JSType innerType = ((JSSpreadExpression)passedParameterValue).getInnerExpressionType();
          typeName = innerType == null ? null : getTypeText(innerType, anchorParent);
        }
      }
      else {
        JSType type = JSResolveUtil.getExpressionJSType(passedParameterValue);
        typeName = type == null ? null : getTypeText(type, anchorParent);
      }

      if (i != 0) template.addTextSegment(", ");
      if (hasSpread) template.addTextSegment("...");
      Expression expression = new ConstantNode(var);
      template.addVariable(var, expression, expression, true);
      if (typeName != null) {
        template.addTextSegment(":");
        addTypeVariable(template, var, callExpressionContext, typeName);
      }
    }
  }

  @Override
  protected void addReturnType(Template template, JSReferenceExpression referenceExpression, @NotNull PsiElement anchorParent) {
    guessTypeAndAddTemplateVariable(template, referenceExpression, anchorParent, true);
  }

  @Override
  protected void addBody(Template template, JSReferenceExpression refExpr, @NotNull PsiElement anchorParent) {
    template.addTextSegment("\n");
    template.addSelectionStartVariable();
    appendFunctionBody(template, refExpr, anchorParent);
    template.addSelectionEndVariable();
    template.addEndVariable();
    template.addTextSegment("\n");
  }

  protected void appendFunctionBody(Template template, JSReferenceExpression refExpr, PsiElement anchorParent) {
    PsiElement parent = refExpr.getParent();
    JSType expectedType = parent instanceof JSCallExpression
                          ? JSDialectSpecificHandlersFactory.findExpectedType((JSExpression)parent)
                          : null;
    String methodName = refExpr.getReferenceName();
    assert methodName != null;
    template.addTextSegment(CreateJSFunctionIntentionAction.getImplementedFunctionBodyText(
      parent instanceof JSNewExpression, anchorParent.getProject(), isAssignmentTarget(parent, expectedType), expectedType, methodName,
      refExpr));
  }

  private static boolean isAssignmentTarget(PsiElement parent, JSType expectedType) {
    PsiElement parentParent = parent == null ? null : parent.getParent();
    return expectedType != null
           || parentParent instanceof JSAssignmentExpression && ((JSAssignmentExpression)parentParent).getROperand() == parent
           || parentParent instanceof JSVariable && ((JSVariable)parentParent).getInitializer() == parent
           || parentParent instanceof JSReturnStatement
           || parentParent instanceof JSArgumentList;
  }
}
