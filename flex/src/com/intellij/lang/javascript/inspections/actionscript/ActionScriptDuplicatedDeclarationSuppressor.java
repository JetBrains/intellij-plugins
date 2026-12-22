// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInspection.InspectionSuppressor;
import com.intellij.codeInspection.SuppressQuickFix;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.psi.PsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Applies the ActionScript rules to the duplicate declaration warning of the JavaScript inspection.
 * The inspection keeps a warning only when {@link ActionScriptDuplicatesCheckUtil} finds a duplicate that is not a compiler error.
 * {@link ActionScriptAnnotatingVisitor} reports the compiler errors.
 */
public final class ActionScriptDuplicatedDeclarationSuppressor implements InspectionSuppressor {
  private static final String DUPLICATED_DECLARATION_TOOL_ID = "JSDuplicatedDeclaration";

  @Override
  public boolean isSuppressedFor(@NotNull PsiElement element, @NotNull String toolId) {
    if (!DUPLICATED_DECLARATION_TOOL_ID.equals(toolId)) return false;
    JSNamedElement declaration = PsiTreeUtil.getParentOfType(element, JSNamedElement.class, false);
    if (declaration == null || !ActionScriptDialectDetector.isActionScript(declaration)) return false;
    ActionScriptDuplicatesCheckUtil.Duplicate duplicate = ActionScriptDuplicatesCheckUtil.checkDuplicates(declaration);
    return duplicate == null || duplicate.isError();
  }

  @Override
  public SuppressQuickFix @NotNull [] getSuppressActions(@Nullable PsiElement element, @NotNull String toolId) {
    return SuppressQuickFix.EMPTY_ARRAY;
  }
}
