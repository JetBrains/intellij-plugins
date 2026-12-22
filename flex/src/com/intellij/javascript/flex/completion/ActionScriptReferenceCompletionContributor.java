// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.codeInsight.completion.CompletionContributor;
import com.intellij.codeInsight.completion.CompletionParameters;
import com.intellij.codeInsight.completion.CompletionResultSet;
import com.intellij.codeInsight.completion.CompletionType;
import com.intellij.codeInsight.completion.PrioritizedLookupElement;
import com.intellij.codeInsight.lookup.CommaTailType;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.lang.ecmascript6.completion.ES6MemberAccessCompletionContributor;
import com.intellij.lang.javascript.completion.JSInsertHandler;
import com.intellij.lang.javascript.completion.JSKeywordsCompletionProvider;
import com.intellij.lang.javascript.completion.JSPatternBasedCompletionContributor;
import com.intellij.lang.javascript.completion.JSReferenceCompletionProvider;
import com.intellij.lang.javascript.completion.JSSmartCompletionContributor;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSArgumentList;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSParameterList;
import com.intellij.lang.javascript.psi.JSParameterListElement;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.openapi.project.DumbService;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.util.ArrayUtil;
import com.intellij.util.ProcessingContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Completes the ActionScript references with the ActionScript resolve.
 * <p>
 * The JavaScript reference completion of {@link JSPatternBasedCompletionContributor} gives the JavaScript variants.
 * Thus, at an ActionScript reference, this contributor runs the other providers of that contributor
 * and the contributors after it, but not the JavaScript reference completion.
 * It also skips {@link ES6MemberAccessCompletionContributor}, which adds the {@code this.} variants of the class members.
 */
public final class ActionScriptReferenceCompletionContributor extends CompletionContributor {
  @Override
  public void fillCompletionVariants(@NotNull CompletionParameters parameters, @NotNull CompletionResultSet result) {
    PsiElement position = parameters.getPosition();
    if (!(position.getParent() instanceof JSReferenceExpression referenceExpression) ||
        !JSPatternBasedCompletionContributor.REFERENCE_EXPRESSION_PATTERN.accepts(position) ||
        !ActionScriptDialectDetector.isActionScript(position) ||
        DumbService.isDumb(position.getProject())) {
      return;
    }

    new JSKeywordsCompletionProvider().addCompletionVariants(parameters, new ProcessingContext(), result);
    addReferenceVariants(parameters, referenceExpression, result);

    boolean afterPatternBasedContributor = false;
    List<CompletionContributor> contributors = CompletionContributor.forParameters(parameters);
    for (CompletionContributor contributor : contributors) {
      if (contributor instanceof JSPatternBasedCompletionContributor) {
        afterPatternBasedContributor = true;
        continue;
      }
      if (afterPatternBasedContributor && !result.isStopped() && !(contributor instanceof ES6MemberAccessCompletionContributor)) {
        contributor.fillCompletionVariants(parameters, result);
      }
    }
    result.stopHere();
  }

  private static void addReferenceVariants(@NotNull CompletionParameters parameters,
                                           @NotNull JSReferenceExpression referenceExpression,
                                           @NotNull CompletionResultSet result) {
    if (JSReferenceCompletionProvider.skipReferenceCompletionByContext(parameters.getPosition())) return;

    List<LookupElement> smartVariants = getSmartVariants(referenceExpression);
    Set<String> populatedSmartVariants = new HashSet<>();
    if (smartVariants != null) {
      for (LookupElement element : smartVariants) {
        populatedSmartVariants.add(element.getLookupString());
        JSReferenceCompletionProvider.addVariant(element, result);
      }
      if (parameters.getCompletionType() == CompletionType.SMART) return;
    }

    PsiFile containingFile = referenceExpression.getContainingFile();
    ActionScriptReferenceCompletionUtil.calcDefaultVariants(referenceExpression, containingFile, populatedSmartVariants, parameters, result);
  }

  /**
   * A copy of the package-private {@code JSSmartCompletionVariantsHandler.getSmartVariants}.
   *
   * @return null if there is no smart context
   */
  private static @Nullable List<LookupElement> getSmartVariants(@NotNull JSReferenceExpression expression) {
    JSSmartCompletionContributor contributor = JSSmartCompletionContributor.EP_NAME.forLanguage(expression.getLanguage());
    if (contributor == null) return null;
    List<LookupElement> variants = contributor.getSmartCompletionVariants(expression);
    if (variants == null) return null;
    if (!variants.isEmpty() && expression.getParent() instanceof JSArgumentList argumentList &&
        ActionScriptResolveUtil.findParameterForUsedArgument(expression, argumentList) instanceof JSParameter parameter &&
        parameter.getParent() instanceof JSParameterList parameterList) {
      JSParameterListElement[] parameters = parameterList.getParameters();
      int index = ArrayUtil.indexOf(parameters, parameter);
      if (index >= 0 && index + 1 < parameters.length && !parameters[index + 1].isOptional() && !parameters[index + 1].isRest()) {
        for (LookupElement variant : variants) {
          LookupElement element = variant instanceof PrioritizedLookupElement<?> prioritized ? prioritized.getDelegate() : variant;
          element.putUserData(JSInsertHandler.FORCED_TAIL_TYPE, CommaTailType.INSTANCE);
        }
      }
    }
    return variants;
  }
}
