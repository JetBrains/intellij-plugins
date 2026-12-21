// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.refactoring.introduceField;

import com.intellij.lang.javascript.JSLanguageDialect;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.refactoring.introduce.ActionScriptIntroduceUtil;
import com.intellij.lang.javascript.refactoring.introduce.BaseIntroduceSettings;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateMembersUtil;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Introduce Field handler of ActionScript.
 * It declares the field with {@code var} and a type, refers to the field without {@code this},
 * and finds the class of an MXML file. It uses the dialog, not the in-place mode.
 */
public class ActionScriptIntroduceFieldHandler extends JSIntroduceFieldHandler {
  @Override
  protected @Nullable List<Pair<JSExpression, TextRange>> getCandidateExpressions(@NotNull Editor editor,
                                                                                  @NotNull PsiFile file,
                                                                                  int start,
                                                                                  int end) {
    List<Pair<JSExpression, TextRange>> candidates = super.getCandidateExpressions(editor, file, start, end);
    if (candidates == null || candidates.isEmpty()) return candidates;
    if (ActionScriptResolveUtil.isInsideAnonymousEventHandler(candidates.get(0).first)) {
      return null;
    }
    candidates = ContainerUtil.filter(candidates, candidate -> !ActionScriptIntroduceUtil.isInvalidReference(candidate.first));
    if (candidates.isEmpty()) {
      showDefaultErrorHint(editor, file);
      return null;
    }
    return candidates;
  }

  @Override
  protected boolean isInplaceIntroduce(Editor editor, PsiElement scope, PsiFile file) {
    return false;
  }

  @Override
  public String getDeclText(BaseIntroduceContext<BaseIntroduceSettings> baseIntroduceContext, JSElement anchor) {
    return prependAccessModifier(baseIntroduceContext, calcDeclText(baseIntroduceContext, "var", anchor));
  }

  @Override
  protected boolean shouldAddTypeAnnotation(JSExpression expression, BaseIntroduceSettings settings) {
    return true;
  }

  @Override
  public JSExpression createRefExpr(PsiElement context,
                                    BaseIntroduceSettings settings,
                                    PsiElement scope,
                                    JSLanguageDialect languageDialect) {
    return JSPsiElementFactory.createJSExpression(settings.getVariableName(), context);
  }

  /**
   * Replaces the type of the declaration with the ActionScript type, and imports that type.
   */
  @Override
  public Pair<JSVarStatement, Boolean> prepareDeclaration(String varDeclText,
                                                          BaseIntroduceContext<BaseIntroduceSettings> context,
                                                          Project project,
                                                          @Nullable JSLanguageDialect languageDialect,
                                                          JSElement anchorStatement,
                                                          Editor editor) throws IncorrectOperationException {
    String declarationStart = getDeclText(context, anchorStatement);
    if (varDeclText.equals(declarationStart) || varDeclText.startsWith(declarationStart + ":")) {
      String type = ActionScriptIntroduceUtil.evaluateType(context.expressionDescriptor, context.settings.getVariableType());
      varDeclText = type == null ? declarationStart : declarationStart + ":" + type;
    }
    if (((JSIntroduceFieldSettings)context.settings).getInitializationPlace() == JSIntroduceFieldSettings.InitializationPlace.Constructor) {
      addConstructorIfMissing(context.expressionDescriptor.first, project);
    }
    return super.prepareDeclaration(varDeclText, context, project, languageDialect, anchorStatement, editor);
  }

  /**
   * Adds an empty ActionScript constructor, so that the base handler does not create a JavaScript {@code constructor}.
   */
  private void addConstructorIfMissing(@NotNull JSExpression expression, @NotNull Project project) {
    JSClass jsClass = findContainingClass(expression);
    if (jsClass == null || jsClass.getConstructor() != null) return;
    JSAttributeList attributeList = jsClass.getAttributeList();
    boolean isPublic = attributeList != null && attributeList.getAccessType() == JSAttributeList.AccessType.PUBLIC;
    String text = (isPublic ? "public " : "") + "function " + jsClass.getName() + "() {}";
    ActionScriptCreateMembersUtil.addOneMethodToClass(jsClass, project, text, null);
  }

  /**
   * Finds the class member before which the field goes.
   * In an anonymous event handler of MXML, or in an MXML script, the anchor is the class of the MXML file.
   */
  @Override
  protected JSElement findAnchor(BaseIntroduceContext<BaseIntroduceSettings> context, boolean replaceAllOccurrences) {
    JSExpression expression = context.expressionDescriptor.first;
    JSElement anchor = super.findAnchor(context, replaceAllOccurrences);
    JSFunctionExpression functionExpression = PsiTreeUtil.getParentOfType(expression, JSFunctionExpression.class);
    if (anchor != null && !(functionExpression != null && ActionScriptResolveUtil.isAnonymousEventHandler(functionExpression))) {
      return anchor;
    }
    JSElement parent = PsiTreeUtil.getParentOfType(expression, JSFile.class, JSClass.class);
    if (parent instanceof JSFile && ActionScriptResolveUtil.getClassReferenceForXmlFromContext(parent) instanceof JSClass jsClass) {
      return jsClass;
    }
    return parent;
  }

  @Override
  protected JSElement getAnchorToAddMethod(BaseIntroduceContext<BaseIntroduceSettings> context) {
    return ActionScriptIntroduceUtil.getAnchorToInsert(
      context.settings.isReplaceAllOccurrences() ? context.occurrences : new JSExpression[]{context.expressionDescriptor.first});
  }

  @Override
  protected @Nullable JSClass findContainingClass(@NotNull PsiElement element) {
    return ActionScriptResolveUtil.getClassOfContext(element);
  }
}
