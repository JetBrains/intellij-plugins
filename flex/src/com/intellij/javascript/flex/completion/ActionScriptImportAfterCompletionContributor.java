// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.codeInsight.completion.CompletionContributor;
import com.intellij.codeInsight.completion.CompletionParameters;
import com.intellij.codeInsight.completion.CompletionResultSet;
import com.intellij.codeInsight.completion.InsertionContext;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.codeInsight.lookup.LookupElementBuilder;
import com.intellij.codeInsight.lookup.LookupElementDecorator;
import com.intellij.lang.javascript.completion.JSInsertHandler;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * Imports the completed ActionScript element after the insertion of a lookup element with {@link JSInsertHandler}.
 * <p>
 * {@link JSInsertHandler} does not know ActionScript, so this contributor adds the import to the lookup elements of the
 * contributors after it.
 * In an import statement, it removes the parentheses that {@link JSInsertHandler} adds after a function name.
 */
public final class ActionScriptImportAfterCompletionContributor extends CompletionContributor {
  @Override
  public void fillCompletionVariants(@NotNull CompletionParameters parameters, @NotNull CompletionResultSet result) {
    if (!ActionScriptDialectDetector.isActionScript(parameters.getPosition())) return;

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
      boolean inImportStatement = isInImportStatement(context, offsetToImport);
      decorator.getDelegate().handleInsert(context);
      if (inImportStatement) removeParenthesesAtCaret(context);
      addImport(context, item, offsetToImport);
    });
  }

  private static boolean isInImportStatement(@NotNull InsertionContext context, int offset) {
    PsiDocumentManager.getInstance(context.getProject()).commitDocument(context.getDocument());
    PsiElement elementAtOffset = context.getFile().findElementAt(offset);
    PsiElement parent = elementAtOffset != null ? elementAtOffset.getParent() : null;
    return parent != null && parent.getParent() instanceof JSImportStatement;
  }

  private static void removeParenthesesAtCaret(@NotNull InsertionContext context) {
    Document document = context.getDocument();
    int caretOffset = context.getEditor().getCaretModel().getOffset();
    CharSequence text = document.getCharsSequence();
    int start;
    if (caretOffset >= 2 && StringUtil.startsWith(text, caretOffset - 2, "()")) {
      start = caretOffset - 2;
    }
    else if (caretOffset >= 1 && StringUtil.startsWith(text, caretOffset - 1, "()")) {
      start = caretOffset - 1;
    }
    else {
      return;
    }
    document.deleteString(start, start + 2);
    context.getEditor().getCaretModel().moveToOffset(start);
  }

  private static void addImport(@NotNull InsertionContext context, @NotNull LookupElement item, int offsetToImport) {
    String lookupString = item.getLookupString();
    if (lookupString.endsWith("()") || lookupString.endsWith("[]")) return;
    PsiElement itemElement = item.getPsiElement();
    PsiElement element = itemElement != null && itemElement.isValid() ? itemElement : null;
    if (element == null || !ActionScriptDialectDetector.isActionScript(element)) return;

    PsiDocumentManager.getInstance(context.getProject()).commitAllDocuments();
    PsiElement elementAtOffset = context.getFile().findElementAt(offsetToImport);
    if (elementAtOffset != null) {
      ActionScriptCompletionImportUtil.addImportAfterCompletion(context, offsetToImport, elementAtOffset, element);
    }
  }
}
