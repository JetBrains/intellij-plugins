// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * Inserts an ActionScript cast and imports the cast type.
 */
public final class ActionScriptInsertCastFix extends JSInsertCastFix {
  private final String myType;

  public ActionScriptInsertCastFix(String type, @NotNull JSExpression expression) {
    super(type, expression);
    myType = type;
  }

  @Override
  protected String getShortestType(@NotNull PsiElement context) {
    return ImportUtils.importAndShortenReference(myType, context, true, true).first;
  }
}
