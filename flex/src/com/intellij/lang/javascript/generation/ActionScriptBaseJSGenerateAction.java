package com.intellij.lang.javascript.generation;

import com.intellij.codeInsight.actions.BaseCodeInsightAction;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiUtilBase;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


public abstract class ActionScriptBaseJSGenerateAction extends BaseJSGenerateAction {

  @Override
  protected @Nullable PsiElement getMemberContainer(@Nullable VirtualFile file, @Nullable Editor editor, @Nullable PsiFile psiFile) {
    if (file != null && psiFile != null && editor != null) {
      return ActionScriptGenerateUtil.findClassOrObjectLiteral(psiFile, editor);
    }
    return null;
  }

  /**
   * Invokes the handler in the injected editor of an MXML script, so the handler finds the code at the caret.
   */
  @Override
  public void actionPerformed(@NotNull AnActionEvent e) {
    Project project = e.getProject();
    Editor editor = e.getData(CommonDataKeys.EDITOR);
    VirtualFile file = e.getData(CommonDataKeys.VIRTUAL_FILE);
    if (project == null || editor == null || file == null || !FlexSupportLoader.isFlexMxmFile(file)) {
      super.actionPerformed(e);
      return;
    }
    Editor injectedEditor = BaseCodeInsightAction.getInjectedEditor(project, editor);
    PsiFile psiFile = PsiUtilBase.getPsiFileInEditor(injectedEditor, project);
    if (psiFile != null) getGenerateHandler().invoke(project, injectedEditor, psiFile);
  }

  @Override
  protected boolean isApplicableForMemberContainer(@NotNull PsiElement jsClass, PsiFile psiFile, @NotNull Editor editor) {
    return super.isApplicableForMemberContainer(jsClass, psiFile, editor) &&
           ActionScriptDialectDetector.isActionScript(jsClass);
  }
}
