// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.codeInsight.completion.CompletionContributor;
import com.intellij.codeInsight.completion.CompletionParameters;
import com.intellij.codeInsight.completion.CompletionResultSet;
import com.intellij.codeInsight.completion.LegacyCompletionContributor;
import com.intellij.lang.javascript.psi.impl.FlexPropertyReference;
import com.intellij.psi.PsiReference;
import org.jetbrains.annotations.NotNull;

/**
 * Completes a .properties reference in an ActionScript literal without the JavaScript completion.
 */
final class FlexPropertyReferenceCompletionContributor extends CompletionContributor {
  @Override
  public void fillCompletionVariants(@NotNull CompletionParameters parameters, @NotNull CompletionResultSet result) {
    PsiReference ref = parameters.getPosition().getContainingFile().findReferenceAt(parameters.getOffset());
    if (ref instanceof FlexPropertyReference) {
      LegacyCompletionContributor.completeReference(parameters, result);
      result.stopHere();
    }
  }
}
