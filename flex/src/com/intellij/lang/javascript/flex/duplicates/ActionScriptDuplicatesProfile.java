// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.flex.duplicates;

import com.intellij.dupLocator.JSDuplicatesProfile;
import com.intellij.lang.Language;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * The duplicates profile of ActionScript. It uses the duplicate options of ActionScript, not of JavaScript.
 */
public final class ActionScriptDuplicatesProfile extends JSDuplicatesProfile {
  @Override
  public boolean isMyLanguage(@NotNull Language language) {
    return language.isKindOf(FlexSupportLoader.ECMA_SCRIPT_L4);
  }

  @Override
  public @NotNull Language getLanguage(@NotNull PsiElement element) {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }
}
