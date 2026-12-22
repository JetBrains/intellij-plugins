// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.codeInsight.completion.PrefixMatcher;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceListMember;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptClassBase;
import com.intellij.lang.javascript.psi.resolve.CompletionResultSink;
import com.intellij.lang.javascript.psi.resolve.JSCompletionPlaceFilter;
import com.intellij.lang.javascript.psi.resolve.JSDefaultPlaceFilters;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ResolveProcessor;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * The completion result sink for ActionScript references.
 * It gives the members of each base class a lower priority than the members of its subclass.
 */
public final class ActionScriptCompletionResultSink extends CompletionResultSink {
  public ActionScriptCompletionResultSink(@Nullable PsiElement place,
                                          @Nullable PrefixMatcher matcher,
                                          @NotNull Set<String> ignoredNames,
                                          boolean firstOverloadOnly,
                                          boolean global) {
    super(place, matcher, ignoredNames, firstOverloadOnly, global);
  }

  /**
   * Accepts each variant at a reference expression, except at a constructor name, in a reference list and in a strict type context.
   */
  @Override
  protected @NotNull JSCompletionPlaceFilter createPlaceFilter(@NotNull PsiElement place) {
    if (place instanceof JSReferenceExpression reference &&
        !ResolveProcessor.completeConstructorName(place) &&
        !(place.getParent() instanceof JSReferenceListMember) &&
        !JSResolveUtil.isExprInTypeContext(reference)) {
      return JSDefaultPlaceFilters.ANY;
    }
    return super.createPlaceFilter(place);
  }

  @Override
  public void startingParent(PsiElement parent, boolean isToProcessMembers) {
    if (parent instanceof ActionScriptClassBase<?>) {
      List<PsiElement> results = getResults();
      // If the parent is the last result, give it the priority of its members. The members are visited later.
      int scopeBound = results == null ? 0 :
                       !results.isEmpty() && results.get(results.size() - 1) == parent ? results.size() - 1 : results.size();
      if (scopeBound > 0) myCurrentNestingLevel++;
      return;
    }
    super.startingParent(parent, isToProcessMembers);
  }
}
