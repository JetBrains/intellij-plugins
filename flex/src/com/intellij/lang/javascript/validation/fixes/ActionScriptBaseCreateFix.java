// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.template.Expression;
import com.intellij.codeInsight.template.Template;
import com.intellij.codeInsight.template.impl.ConstantNode;
import com.intellij.lang.javascript.DialectDetector;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.openapi.application.WriteAction;
import com.intellij.psi.PsiElement;

public final class ActionScriptBaseCreateFix {
  private ActionScriptBaseCreateFix() {
  }

  public static void addTypeVariable(Template template, String var, PsiElement context, String typeName) {
    // the import changes only an ActionScript file; a ModCommand form builds the template in a read action without a write action
    String type = context != null && !DialectDetector.isActionScript(context)
                  ? typeName
                  : WriteAction.compute(() -> ImportUtils.importAndShortenReference(typeName, context, true, true).first);
    Expression paramTypeExpr = new ConstantNode(type);
    template.addVariable(var + "Type", paramTypeExpr, paramTypeExpr, true);
  }
}
