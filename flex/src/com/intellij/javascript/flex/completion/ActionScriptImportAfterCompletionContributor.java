// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.codeInsight.completion.CompletionContributor;
import com.intellij.codeInsight.completion.CompletionParameters;
import com.intellij.codeInsight.completion.CompletionResultSet;
import com.intellij.codeInsight.completion.InsertionContext;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.codeInsight.lookup.LookupElementBuilder;
import com.intellij.codeInsight.lookup.LookupElementDecorator;
import com.intellij.lang.javascript.DialectDetector;
import com.intellij.lang.javascript.completion.JSInsertHandler;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * Imports the completed ActionScript element after the insertion of a lookup element with {@link JSInsertHandler}.
 * <p>
 * {@link JSInsertHandler} does not know ActionScript, so this contributor adds the import to the lookup elements of the
 * contributors after it.
 */
public final class ActionScriptImportAfterCompletionContributor extends CompletionContributor {
  @Override
  public void fillCompletionVariants(@NotNull CompletionParameters parameters, @NotNull CompletionResultSet result) {
    if (!DialectDetector.isActionScript(parameters.getPosition())) return;

    result.runRemainingContributors(parameters, completionResult -> {
      result.passResult(completionResult.withLookupElement(withImport(completionResult.getLookupElement())));
    });
    result.stopHere();
  }

  private static @NotNull LookupElement withImport(@NotNull LookupElement item) {
    LookupElementBuilder builder = item.as(LookupElementBuilder.class);
    if (builder == null || !(builder.getInsertHandler() instanceof JSInsertHandler)) return item;
    return LookupElementDecorator.withInsertHandler(item, (context, decorator) -> {
      int offsetToImport = context.getStartOffset();
      decorator.getDelegate().handleInsert(context);
      addImport(context, item, offsetToImport);
    });
  }

  private static void addImport(@NotNull InsertionContext context, @NotNull LookupElement item, int offsetToImport) {
    String lookupString = item.getLookupString();
    if (lookupString.endsWith("()") || lookupString.endsWith("[]")) return;
    PsiElement itemElement = item.getPsiElement();
    PsiElement element = itemElement != null && itemElement.isValid() ? itemElement : null;
    if (element == null || !DialectDetector.isActionScript(element)) return;

    PsiDocumentManager.getInstance(context.getProject()).commitAllDocuments();
    PsiElement elementAtOffset = context.getFile().findElementAt(offsetToImport);
    if (elementAtOffset != null) {
      ActionScriptCompletionImportUtil.addImportAfterCompletion(context, offsetToImport, elementAtOffset, element);
    }
  }
}
