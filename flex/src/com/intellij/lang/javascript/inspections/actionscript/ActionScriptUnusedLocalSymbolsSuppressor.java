// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInspection.InspectionSuppressor;
import com.intellij.codeInspection.SuppressQuickFix;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Applies the ActionScript rules to the unused local symbol warnings.
 * A parameter of a function expression often has a signature that a callback API defines, so it is not reported.
 * A declaration of an MXML script is a member of the MXML class, so only a private one is a local symbol.
 */
public final class ActionScriptUnusedLocalSymbolsSuppressor implements InspectionSuppressor {
  private static final String UNUSED_LOCAL_SYMBOLS_TOOL_ID = "JSUnusedLocalSymbols";

  @Override
  public boolean isSuppressedFor(@NotNull PsiElement element, @NotNull String toolId) {
    if (!UNUSED_LOCAL_SYMBOLS_TOOL_ID.equals(toolId)) return false;
    JSNamedElement declaration = PsiTreeUtil.getParentOfType(element, JSNamedElement.class, false);
    if (declaration == null || !ActionScriptDialectDetector.isActionScript(declaration)) return false;
    if (declaration instanceof JSParameter parameter) {
      return parameter.getDeclaringFunction() instanceof JSFunctionExpression;
    }
    if (JSResolveUtil.findParent(declaration) instanceof JSClass ||
        !(ActionScriptResolveUtil.findParent(declaration) instanceof JSClass)) {
      return false;
    }
    JSAttributeList attributeList = declaration instanceof JSAttributeListOwner owner ? owner.getAttributeList() : null;
    return attributeList == null || attributeList.getAccessType() != JSAttributeList.AccessType.PRIVATE;
  }

  @Override
  public SuppressQuickFix @NotNull [] getSuppressActions(@Nullable PsiElement element, @NotNull String toolId) {
    return SuppressQuickFix.EMPTY_ARRAY;
  }
}
