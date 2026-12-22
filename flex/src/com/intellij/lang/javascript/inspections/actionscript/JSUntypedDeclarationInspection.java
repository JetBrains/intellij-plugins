// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.

package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInsight.template.Template;
import com.intellij.codeInsight.template.TemplateManager;
import com.intellij.codeInsight.template.impl.ConstantNode;
import com.intellij.codeInsight.template.impl.MacroCallNode;
import com.intellij.codeInsight.template.macro.MacroFactory;
import com.intellij.codeInspection.LocalInspectionToolSession;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.ide.util.PsiNavigationSupport;
import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.flex.FlexBundle;
import com.intellij.lang.javascript.inspections.JSInspection;
import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ActionScriptTypeUtils;
import com.intellij.lang.javascript.validation.fixes.ActionScriptBaseCreateFix;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.pom.Navigatable;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public final class JSUntypedDeclarationInspection extends JSInspection {

  @Override
  protected @NotNull JSElementVisitor createVisitor(final @NotNull ProblemsHolder holder, @NotNull LocalInspectionToolSession session) {
    return new JSElementVisitor() {
      @Override public void visitJSVariable(final @NotNull JSVariable node) {
        process(node, holder);
      }

      @Override public void visitJSFunctionExpression(final @NotNull JSFunctionExpression node) {
        process(node, holder);
      }

      @Override public void visitJSFunctionDeclaration(final @NotNull JSFunction node) {
        if (node.isConstructor() || node.isSetProperty()) return;
        process(node, holder);
      }
    };
  }

  private static void process(final JSNamedElement node, final ProblemsHolder holder) {
    if (!ActionScriptDialectDetector.isActionScript(node)) return;
    ASTNode nameIdentifier = node.findNameIdentifier();

    if ((nameIdentifier != null || node instanceof JSFunction) &&
        ActionScriptPsiImplUtil.getTypeFromDeclaration(node) == null &&
        (!(node instanceof JSParameter) || !((JSParameter)node).isRest())
      ) {
      if (node instanceof JSFunctionExpression &&
          nameIdentifier !=  null &&
          PsiTreeUtil.getParentOfType(nameIdentifier.getPsi(), JSFunction.class) != node) {
        nameIdentifier = null;
      }

      LocalQuickFix[] fixes = holder.isOnTheFly() ? new LocalQuickFix[]{new AddTypeToDclFix()} : LocalQuickFix.EMPTY_ARRAY;
      holder.registerProblem(
        (nameIdentifier != null ? nameIdentifier:node.getNode().findChildByType(JSTokenTypes.FUNCTION_KEYWORD)).getPsi(),
        FlexBundle.message(
          node instanceof JSFunction ? "js.untyped.function.problem":"js.untyped.variable.problem",
          nameIdentifier != null ? nameIdentifier.getText():"anonymous"
        ),
        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
        fixes
      );
    }
  }

  private static class AddTypeToDclFix implements LocalQuickFix {

    @Override
    public @NotNull String getFamilyName() {
      return FlexBundle.message("js.untyped.declaration.problem.addtype.fix");
    }

    @Override
    public void applyFix(final @NotNull Project project, final @NotNull ProblemDescriptor descriptor) {
      PsiElement anchor = descriptor.getPsiElement();
      final PsiFile containingFile = anchor.getContainingFile();

      PsiElement parent = anchor.getParent();
      if (parent instanceof JSFunction) {
        anchor = ((JSFunction)parent).getParameterList();
      }

      Navigatable openDescriptor = PsiNavigationSupport.getInstance()
                                                       .createNavigatable(project, containingFile.getVirtualFile(),
                                                                          anchor.getTextRange().getEndOffset());
      openDescriptor.navigate(true);
      Editor textEditor = FileEditorManager.getInstance(project).getSelectedTextEditor();
      TemplateManager templateManager = TemplateManager.getInstance(project);

      final Template t = templateManager.createTemplate("","");
      t.addTextSegment(":");

      JSType detectedTypeFromUsage = ActionScriptTypeUtils.detectTypeFromUsage(parent);

      if (detectedTypeFromUsage != null) {
        ActionScriptBaseCreateFix.addTypeVariable(t, "a", anchor, detectedTypeFromUsage.getTypeText(JSType.TypeTextFormat.CODE));
      }
      else {
        String defaultValue = "uint";
        if (ApplicationManager.getApplication().isUnitTestMode()) {
          t.addTextSegment(defaultValue);
        } else {
          t.addVariable("a", new MacroCallNode(MacroFactory.createMacro("complete")), new ConstantNode(defaultValue), true);
        }
      }

      templateManager.startTemplate(textEditor, t);
    }
  }
}
