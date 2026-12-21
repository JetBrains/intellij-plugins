// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.FileModificationService;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.lang.javascript.flex.ECMAScriptImportOptimizer;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.lang.javascript.refactoring.FormatFixer;
import com.intellij.lang.javascript.refactoring.util.JSRefactoringUtil;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.search.searches.ReferencesSearch;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.IncorrectOperationException;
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
  public void applyFix(@NotNull Project project, @NotNull ProblemDescriptor descriptor) {
    invoke(descriptor.getPsiElement());
  }

  @Override
  public void invoke(@NotNull Project project, Editor editor, PsiFile psiFile) throws IncorrectOperationException {
    if (editor != null) {
      PsiElement element = psiFile.findElementAt(editor.getCaretModel().getOffset());
      if (element != null) invoke(element);
    }
  }

  private void invoke(@NotNull PsiElement element) {
    JSFunction function = PsiTreeUtil.getNonStrictParentOfType(element, JSFunction.class);
    if (function == null) return;
    Collection<JSReferenceExpression> usages = Collections.synchronizedCollection(new HashSet<>());
    ReferencesSearch.search(function, function.getUseScope()).forEach(psiReference -> {
      if (psiReference.getElement() instanceof JSReferenceExpression refExpr && refExpr.getQualifier() != null) {
        usages.add(refExpr);
      }
      return true;
    });

    Collection<PsiElement> elementsToWrite = new ArrayList<>();
    elementsToWrite.add(element);
    elementsToWrite.addAll(usages);
    if (!FileModificationService.getInstance().preparePsiElementsForWrite(elementsToWrite)) {
      return;
    }

    JSClass clazz = JSUtils.getMemberContainingClass(function);
    WriteAction.run(() -> {
      JSAttributeListWrapper wrapper = new ActionScriptAttributeListWrapper(function);
      wrapper.overrideModifier(JSAttributeList.ModifierType.STATIC, true);
      wrapper.overrideModifier(JSAttributeList.ModifierType.FINAL, false);
      wrapper.applyTo(function);
      qualifyUsages(usages, clazz);
    });
  }

  @Override
  protected void qualifyUsages(@NotNull Collection<JSReferenceExpression> usages, JSClass clazz) {
    List<FormatFixer> formatters = new ArrayList<>();
    Collection<PsiFile> filesToOptimizeImports = new HashSet<>();
    for (JSReferenceExpression refExpr : usages) {
      JSClass currentClass = ActionScriptResolveUtil.getClassOfContext(refExpr);
      if (currentClass != null && currentClass.isEquivalentTo(clazz)) {
        JSRefactoringUtil.makeQualified(refExpr, null, false);
      }
      else {
        if (ImportUtils.needsImport(ActionScriptResolveUtil.getPackageNameFromPlace(refExpr), clazz)) {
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
