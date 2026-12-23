// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.psi.impl;

import com.intellij.lang.javascript.JSLanguageUtil;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.parsing.JavaScriptParserBase;
import com.intellij.lang.javascript.psi.impl.JSExpressionCodeFragmentImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * The ActionScript expression of a text field without a context element, for example a class name or a package name.
 * It resolves the global ActionScript declarations, such as the top-level packages and classes.
 */
public final class ActionScriptExpressionCodeFragmentImpl extends JSExpressionCodeFragmentImpl {
  public ActionScriptExpressionCodeFragmentImpl(@NotNull Project project,
                                                @NotNull CharSequence text,
                                                @Nullable JavaScriptParserBase.ForceContext forceContext) {
    super(project, "fragment." + JSLanguageUtil.getDefaultExtension(FlexSupportLoader.ECMA_SCRIPT_L4), text, true, forceContext);
  }

  @Override
  public List<?> getTopLevelVariants(PsiElement context) {
    return Collections.emptyList();
  }

  @Override
  public boolean processDeclarations(@NotNull PsiScopeProcessor processor,
                                     @NotNull ResolveState state,
                                     @Nullable PsiElement lastParent,
                                     @NotNull PsiElement place) {
    if (!super.processDeclarations(processor, state, lastParent, place)) return false;
    if (lastParent == null) return true;
    // finds the MXML classes
    if (!ActionScriptResolveUtil.tryResolveImports(processor, this, place)) return false;
    if (getContext() != null) return true;
    return ActionScriptResolveUtil.processGlobalActionScriptThings(processor, state, place, this);
  }
}
