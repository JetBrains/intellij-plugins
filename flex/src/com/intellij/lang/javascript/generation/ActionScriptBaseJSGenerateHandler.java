// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.codeInsight.FileModificationService;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;

/**
 * The base class of the ActionScript generate handlers.
 * It finds the class with {@link ActionScriptGenerateUtil#findClassOrObjectLiteral}, also in MXML files.
 */
public abstract class ActionScriptBaseJSGenerateHandler extends BaseJSGenerateHandler {
  protected ActionScriptBaseJSGenerateHandler() {
  }

  protected ActionScriptBaseJSGenerateHandler(boolean skipMemberChooserDialog) {
    super(skipMemberChooserDialog);
  }

  @Override
  public void invoke(@NotNull Project project, @NotNull Editor editor, @NotNull PsiFile psiFile) {
    if (!FileModificationService.getInstance().prepareFileForWrite(psiFile)) return;
    PsiElement jsClass = ActionScriptGenerateUtil.findClassOrObjectLiteral(psiFile, editor);
    if (jsClass == null) return;
    invokeOnElement(editor, jsClass, psiFile);
  }

  @Override
  public boolean isValidFor(Editor editor, PsiFile file) {
    return isValidForTarget(ActionScriptGenerateUtil.findClassOrObjectLiteral(file, editor));
  }
}
