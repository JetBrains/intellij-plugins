// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript;

import com.intellij.lang.cacheBuilder.WordsScanner;
import com.intellij.lang.javascript.DialectOptionHolder;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.findUsages.JSWordsScanner;
import com.intellij.lang.javascript.findUsages.JavaScriptFindUsagesProvider;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

public final class ActionScriptFindUsagesProvider extends JavaScriptFindUsagesProvider {
  @Override
  public @NotNull String getType(@NotNull PsiElement element) {
    return element instanceof JSAttribute || element instanceof JSAttributeNameValuePair
           ? JavaScriptBundle.message("javascript.language.term.attribute")
           : super.getType(element);
  }

  @Override
  public WordsScanner getWordsScanner() {
    return new JSWordsScanner(DialectOptionHolder.ECMA_4);
  }
}
