// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.codeInsight.completion.CompletionContributor;
import com.intellij.codeInsight.completion.CompletionParameters;
import com.intellij.codeInsight.completion.CompletionResultSet;
import com.intellij.codeInsight.completion.PrioritizedLookupElement;
import com.intellij.codeInsight.lookup.LookupElementBuilder;
import com.intellij.lang.javascript.names.JSNameSuggestionsUtil;
import com.intellij.lang.javascript.psi.JSSourceElement;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * Completes the name of a package-level ActionScript declaration with the name of its file.
 * <p>
 * {@link com.intellij.lang.javascript.completion.JSTypeNameByFileNameCompletionContributor} completes only the file-level declarations.
 */
public final class ActionScriptTypeNameByFileNameCompletionContributor extends CompletionContributor {
  @Override
  public void fillCompletionVariants(@NotNull CompletionParameters parameters, @NotNull CompletionResultSet result) {
    PsiElement position = parameters.getPosition();
    if (!(position.getParent() instanceof JSQualifiedNamedElement element) || element.getNameIdentifier() != position) return;
    if (!(JSResolveUtil.findParent(element) instanceof JSPackageStatement packageStatement)) return;
    if (!isOnlyDeclarationOfItsKind(element, packageStatement)) return;

    VirtualFile file = element.getContainingFile().getOriginalFile().getVirtualFile();
    String capitalizedAsIs = file == null ? null : JSNameSuggestionsUtil.fileNameToElementNameCapitalizeAsIs(element, file);
    if (capitalizedAsIs == null) return;
    result.addElement(PrioritizedLookupElement.withPriority(LookupElementBuilder.create(StringUtil.capitalize(capitalizedAsIs)), -1));
    if (!JSNameSuggestionsUtil.isCapitalizedOnly(element)) {
      result.addElement(PrioritizedLookupElement.withPriority(LookupElementBuilder.create(StringUtil.decapitalize(capitalizedAsIs)), -1));
    }
  }

  private static boolean isOnlyDeclarationOfItsKind(@NotNull JSQualifiedNamedElement element, @NotNull JSPackageStatement packageStatement) {
    boolean foundSameKind = false;
    for (JSSourceElement statement : packageStatement.getStatementListItems()) {
      if (element instanceof JSClass && !(statement instanceof JSClass)) continue;
      if (foundSameKind) return false;
      foundSameKind = true;
    }
    return true;
  }
}
