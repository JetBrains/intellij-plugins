// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex;

import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.openapi.application.QueryExecutorBase;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiReference;
import com.intellij.psi.impl.source.PsiFileImpl;
import com.intellij.psi.search.searches.ReferencesSearch;
import com.intellij.psi.xml.XmlFile;
import com.intellij.util.Processor;
import org.jetbrains.annotations.NotNull;

/**
 * Finds the references to an ActionScript or MXML file as the references to the main declared element of the file.
 * A rename or a move of the file then updates these references.
 */
public final class ActionScriptFileReferencesSearcher extends QueryExecutorBase<PsiReference, ReferencesSearch.SearchParameters> {
  public ActionScriptFileReferencesSearcher() {
    super(true);
  }

  @Override
  public void processQuery(@NotNull ReferencesSearch.SearchParameters queryParameters,
                           @NotNull Processor<? super PsiReference> consumer) {
    PsiElement element = queryParameters.getElementToSearch();
    PsiElement mainDeclaredElement;
    if (element instanceof JSFile && element instanceof PsiFileImpl file) {
      mainDeclaredElement = ActionScriptResolveUtil.findMainDeclaredElement(file);
    }
    else if (element instanceof XmlFile file && FlexSupportLoader.isFlexMxmFile(file)) {
      mainDeclaredElement = XmlBackedJSClassFactory.getXmlBackedClass(file);
    }
    else {
      return;
    }
    if (mainDeclaredElement == null) return;
    ReferencesSearch.searchOptimized(mainDeclaredElement, queryParameters.getEffectiveSearchScope(),
                                     queryParameters.isIgnoreAccessScope(), queryParameters.getOptimizer(), consumer);
  }
}
