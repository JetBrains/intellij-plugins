// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.lang.javascript.flex.ECMAScriptImportOptimizer;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.refactoring.FormatFixer;
import com.intellij.lang.javascript.refactoring.util.JSRefactoringUtil;
import com.intellij.psi.PsiFile;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/**
 * Makes an ActionScript method static and imports its class in the files of the usages.
 */
public final class ActionScriptMakeMethodStaticFix extends MakeMethodStaticFix {
  @Override
  protected void qualifyUsages(@NotNull Collection<JSReferenceExpression> usages, JSClass clazz) {
    List<FormatFixer> formatters = new ArrayList<>();
    Collection<PsiFile> filesToOptimizeImports = new HashSet<>();
    for (JSReferenceExpression refExpr : usages) {
      JSClass currentClass = JSResolveUtil.getClassOfContext(refExpr);
      if (currentClass != null && currentClass.isEquivalentTo(clazz)) {
        JSRefactoringUtil.makeQualified(refExpr, null, false);
      }
      else {
        if (ImportUtils.needsImport(JSResolveUtil.getPackageNameFromPlace(refExpr), clazz)) {
          FormatFixer formatter = ImportUtils.insertImportStatements(refExpr, Collections.singletonList(clazz.getQualifiedName()));
          ContainerUtil.addIfNotNull(formatters, formatter);
        }
        filesToOptimizeImports.add(refExpr.getContainingFile());
        JSRefactoringUtil.makeQualified(refExpr, clazz, true);
      }
    }

    for (PsiFile file : filesToOptimizeImports) {
      formatters.addAll(ECMAScriptImportOptimizer.executeNoFormat(file));
    }
    FormatFixer.fixAll(formatters);
  }
}
