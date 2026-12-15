// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.openapi.editor.Editor;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;

/**
 * Replaces {@link JavaScriptGenerateGetSetAccessorAction}: the action is not available for ActionScript.
 */
public final class ActionScriptGenerateGetSetAccessorAction extends JavaScriptGenerateGetSetAccessorAction {
  @Override
  protected boolean isApplicableForMemberContainer(@NotNull PsiElement jsClass, PsiFile psiFile, @NotNull Editor editor) {
    return !ActionScriptGenerateAccessorHandler.isActionScriptClass(jsClass) && super.isApplicableForMemberContainer(jsClass, psiFile, editor);
  }
}
