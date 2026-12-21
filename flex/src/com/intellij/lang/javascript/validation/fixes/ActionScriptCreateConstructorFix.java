// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.FileModificationService;
import com.intellij.codeInsight.template.Template;
import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.flex.FlexBundle;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSSuperExpression;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.refactoring.FormatFixer;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.SmartPointerManager;
import com.intellij.psi.SmartPsiElementPointer;
import com.intellij.util.ObjectUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;

public final class ActionScriptCreateConstructorFix extends ActionScriptCreateFunctionIntentionAction {

  private final @NotNull SmartPsiElementPointer<JSClass> myClass;
  private final @NotNull SmartPsiElementPointer<JSCallExpression> myNode;
  private final @NotNull String myName;

  private ActionScriptCreateConstructorFix(@NotNull JSClass clazz,
                                           @NotNull JSCallExpression node) {
    super(clazz.getName(), true);
    SmartPointerManager manager = SmartPointerManager.getInstance(clazz.getProject());
    myClass = manager.createSmartPsiElementPointer(clazz);
    myNode = manager.createSmartPsiElementPointer(node);
    myName = StringUtil.notNullize(clazz.getName());
  }

  @Override
  protected void appendFunctionBody(Template template, JSReferenceExpression refExpr, PsiElement anchorParent) {
  }

  @Override
  protected @NotNull Pair<JSReferenceExpression, PsiElement> calculateAnchors(@NotNull PsiElement psiElement) {
    JSClass element = myClass.getElement();
    if (element == null) return Pair.create(null, null);

    ASTNode lbrace = element.getNode().findChildByType(JSTokenTypes.LBRACE);
    JSCallExpression callExpression = myNode.getElement();
    JSExpression methodExpression = callExpression != null ? callExpression.getMethodExpression() : null;
    return Pair.create(ObjectUtils.tryCast(methodExpression, JSReferenceExpression.class), lbrace.getPsi());
  }

  @Override
  protected boolean produceDeclarationInScope(PsiElement element) {
    return true;
  }

  @Override
  public @NotNull String getName() {
    return FlexBundle.message("actionscript.create.constructor.intention.name", myName);
  }

  @Override
  protected void applyFix(final Project project, final PsiElement psiElement, @NotNull PsiFile file, @Nullable Editor editor) {
    JSClass jsClass = myClass.getElement();
    JSCallExpression node = myNode.getElement();
    if (jsClass == null || node == null) return;

    final Collection<String> toImport = new ArrayList<>();
    for (JSExpression argument : node.getArguments()) {
      String type = ActionScriptResolveUtil.getQualifiedExpressionType(argument, argument.getContainingFile());
      if (StringUtil.isNotEmpty(type) && ImportUtils.needsImport(jsClass, StringUtil.getPackageName(type))) {
        toImport.add(type);
      }
    }
    if (!FileModificationService.getInstance().preparePsiElementForWrite(jsClass)) return;
    final Editor finalEditor = BaseCreateFix.getEditor(jsClass.getProject(), jsClass.getContainingFile());
    WriteAction.run(() -> {
      if (!toImport.isEmpty()) {
        FormatFixer formatFixer = ImportUtils.insertImportStatements(jsClass, toImport);
        if (formatFixer != null) {
          formatFixer.fixFormat();
        }
      }
      doApplyFix(project, psiElement, jsClass.getContainingFile(), finalEditor);
    });
  }



  @Override
  protected void buildTemplate(Template template,
                               JSReferenceExpression referenceExpression,
                               boolean staticContext,
                               @NotNull PsiElement anchorParent) {
    if (constructorShouldBePublic()) {
      template.addTextSegment("public ");
    }
    JSClass jsClass = myClass.getElement();
    assert jsClass != null;
    JSCallExpression node = myNode.getElement();
    assert node != null;

    writeFunctionAndName(template, jsClass.getName(), jsClass, jsClass, referenceExpression);
    template.addTextSegment("(");
    addParameters(template, node.getArguments(), node, jsClass);
    template.addTextSegment("){");
    addBody(template, referenceExpression, anchorParent);
    template.addTextSegment("}");
  }

  private boolean constructorShouldBePublic() {
    JSClass contextClass;
    JSClass jsClass = myClass.getElement();
    return jsClass.getAttributeList().getAccessType() == JSAttributeList.AccessType.PUBLIC ||
           (contextClass = ActionScriptResolveUtil.getClassOfContext(myNode.getElement())) != null &&
           JSPsiImplUtils.differentPackageName(ActionScriptResolveUtil.getPackageName(jsClass), ActionScriptResolveUtil.getPackageName(contextClass));
  }

  public static @Nullable ActionScriptCreateConstructorFix createIfApplicable(@NotNull JSCallExpression node) {
    final JSClass clazz;
    JSExpression methodExpression = node.getMethodExpression();
    if (node instanceof JSNewExpression) {
      if (!(methodExpression instanceof JSReferenceExpression)) {
        return null;
      }
      PsiElement resolved = ((JSReferenceExpression)methodExpression).resolve();
      if (!(resolved instanceof JSClass) || resolved instanceof XmlBackedJSClass || ((JSClass)resolved).isInterface()) {
        return null;
      }
      clazz = (JSClass)resolved;
    }
    else {
      if (!(methodExpression instanceof JSSuperExpression)) {
        return null;
      }
      JSClass containingClass = ActionScriptResolveUtil.getClassOfContext(node);
      if (containingClass == null) {
        return null;
      }
      clazz = containingClass.getSuperClasses()[0];
      if (clazz.isInterface()) {
        return null;
      }
    }

    return new ActionScriptCreateConstructorFix(clazz, node);
  }
}
