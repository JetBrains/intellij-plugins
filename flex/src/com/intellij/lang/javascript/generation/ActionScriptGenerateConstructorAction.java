// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.openapi.editor.Editor;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;

/**
 * Replaces {@link JavaScriptGenerateConstructorAction}: it generates ActionScript constructors and is not available in MXML.
 */
public final class ActionScriptGenerateConstructorAction extends JavaScriptGenerateConstructorAction {
  @Override
  protected @NotNull BaseJSGenerateHandler getGenerateHandler() {
    return new ActionScriptGenerateConstructorHandler();
  }

  @Override
  protected boolean isApplicableForMemberContainer(@NotNull PsiElement jsClass, PsiFile psiFile, @NotNull Editor editor) {
    return !(jsClass instanceof XmlBackedJSClass) && super.isApplicableForMemberContainer(jsClass, psiFile, editor);
  }
}
