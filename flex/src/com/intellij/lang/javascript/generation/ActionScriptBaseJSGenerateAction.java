package com.intellij.lang.javascript.generation;

import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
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

  @Override
  protected boolean isApplicableForMemberContainer(@NotNull PsiElement jsClass, PsiFile psiFile, @NotNull Editor editor) {
    return super.isApplicableForMemberContainer(jsClass, psiFile, editor) &&
           ActionScriptDialectDetector.isActionScript(jsClass);
  }
}
