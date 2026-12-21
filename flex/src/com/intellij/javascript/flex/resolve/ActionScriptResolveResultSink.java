// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.resolve;

import com.intellij.lang.javascript.flex.ActionScriptPsiExtensions;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.resolve.JSResolveResult;
import com.intellij.lang.javascript.psi.resolve.ResolveResultSink;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import kotlin.Pair;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Checks that a qualified ActionScript name has the necessary import.
 * A result without the import gets the {@link JSResolveResult.ProblemKind#QUALIFIED_NAME_IS_NOT_IMPORTED} problem.
 * The sink does not filter the overloads, because ActionScript has no overloads.
 */
public class ActionScriptResolveResultSink extends ResolveResultSink {
  public ActionScriptResolveResultSink(@Nullable PsiElement place, @NotNull String name) {
    super(place, name, false, true);
  }

  @Override
  public boolean addResult(@Nullable PsiElement element, @Nullable ResolveState state, @Nullable PsiElement placeTopParent) {
    JSElement importElement = state != null ? state.get(JSResolveResult.IMPORT_KEY) : null;
    Pair<@Nullable JSElement, JSResolveResult.@Nullable ProblemKind> importStatus = ActionScriptPsiExtensions.getInstance()
      .checkActionScriptQualifiedNameHasNecessaryImport(element, importElement, placeTopParent, place, getName());
    if (importStatus != null) {
      if (importStatus.getSecond() != null) {
        addCandidateResult(element, true, importStatus.getSecond());
        return false;
      }
      if (importStatus.getFirst() != importElement) {
        state = (state != null ? state : ResolveState.initial()).put(JSResolveResult.IMPORT_KEY, importStatus.getFirst());
      }
    }
    return super.addResult(element, state, placeTopParent);
  }
}
