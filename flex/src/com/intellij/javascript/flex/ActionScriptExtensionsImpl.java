// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex;

import com.intellij.codeInsight.completion.CompletionParameters;
import com.intellij.codeInsight.completion.CompletionResultSet;
import com.intellij.codeInsight.completion.InsertionContext;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.javascript.flex.completion.ActionScriptCompletionImportUtil;
import com.intellij.javascript.flex.completion.ActionScriptReferenceCompletionUtil;
import com.intellij.lang.javascript.flex.ActionScriptExtensions;
import com.intellij.lang.javascript.psi.JSElvisOwner;
import com.intellij.lang.javascript.validation.fixes.ActionScriptMakeMethodStaticFix;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Set;

public class ActionScriptExtensionsImpl implements ActionScriptExtensions {

  @Override
  public @NotNull Collection<@NotNull LookupElement> calcDefaultVariants(@NotNull JSElvisOwner expression,
                                                                         @NotNull PsiFile containingFile,
                                                                         @NotNull Set<@NotNull String> pushedSmartVariants,
                                                                         @NotNull CompletionParameters parameters,
                                                                         @NotNull CompletionResultSet resultSet) {
    return ActionScriptReferenceCompletionUtil.calcDefaultVariants(expression, containingFile, pushedSmartVariants, parameters, resultSet);
  }

  @Override
  public @NotNull LocalQuickFix createMakeMethodStaticFix() {
    return new ActionScriptMakeMethodStaticFix();
  }

  @Override
  public void addImportAfterCompletion(@NotNull InsertionContext context,
                                       int offsetToImport,
                                       @NotNull PsiElement elementAtOffset,
                                       @NotNull PsiElement element) {
    ActionScriptCompletionImportUtil.addImportAfterCompletion(context, offsetToImport, elementAtOffset, element);
  }
}
