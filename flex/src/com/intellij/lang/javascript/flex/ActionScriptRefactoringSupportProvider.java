// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.flex;

import com.intellij.lang.javascript.refactoring.JavascriptRefactoringSupportProvider;
import com.intellij.lang.javascript.refactoring.introduceField.ActionScriptIntroduceFieldHandler;
import com.intellij.lang.javascript.refactoring.introduceVariable.ActionScriptIntroduceVariableHandler;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.refactoring.RefactoringActionHandler;
import com.intellij.refactoring.changeSignature.ChangeSignatureHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ActionScriptRefactoringSupportProvider extends JavascriptRefactoringSupportProvider {

  @Override
  public boolean isAvailable(@NotNull PsiElement context) {
    PsiFile containingFile = context.getContainingFile();
    return containingFile != null && containingFile.getLanguage().is(FlexSupportLoader.ECMA_SCRIPT_L4);
  }

  @Override
  public @Nullable RefactoringActionHandler getIntroduceVariableHandler() {
    return new ActionScriptIntroduceVariableHandler();
  }

  @Override
  public @Nullable RefactoringActionHandler getIntroduceFieldHandler() {
    return new ActionScriptIntroduceFieldHandler();
  }

  @Override
  public @Nullable RefactoringActionHandler getExtractMethodHandler() {
    return null;
  }

  @Override
  public @Nullable ChangeSignatureHandler getChangeSignatureHandler() {
    return null;
  }

  @Override
  public @Nullable RefactoringActionHandler getIntroduceConstantHandler() {
    return null;
  }

  @Override
  public @Nullable RefactoringActionHandler getPullUpHandler() {
    return null;
  }

  @Override
  public @Nullable RefactoringActionHandler getExtractSuperClassHandler() {
    return null;
  }
}
