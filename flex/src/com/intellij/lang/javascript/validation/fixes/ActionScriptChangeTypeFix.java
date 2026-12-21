// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.flex.ECMAScriptImportOptimizer;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.modcommand.ActionContext;
import com.intellij.modcommand.ModPsiUpdater;
import com.intellij.openapi.util.text.StringUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.PropertyKey;

/**
 * Changes the type of an ActionScript element and imports the new type when it is in another package.
 */
public final class ActionScriptChangeTypeFix extends JSChangeTypeFix {
  private final String myTypeQName;

  public ActionScriptChangeTypeFix(JSNamedElement namedElement,
                                   String typeQName,
                                   @PropertyKey(resourceBundle = JavaScriptBundle.BUNDLE) String nameKey) {
    super(namedElement, typeQName, nameKey);
    myTypeQName = typeQName;
  }

  @Override
  protected void invoke(@NotNull ActionContext context, @NotNull JSNamedElement startElement, @NotNull ModPsiUpdater updater) {
    super.invoke(context, startElement, updater);

    String currentPackage = ActionScriptResolveUtil.getPackageNameFromPlace(startElement);
    if (myTypeQName != null && myTypeQName.contains(".") &&
        JSPsiImplUtils.differentPackageName(StringUtil.getPackageName(myTypeQName), currentPackage)) {
      ImportUtils.doImport(startElement, myTypeQName, true);
      new ECMAScriptImportOptimizer().processFile(startElement.getContainingFile()).run();
    }
  }
}
