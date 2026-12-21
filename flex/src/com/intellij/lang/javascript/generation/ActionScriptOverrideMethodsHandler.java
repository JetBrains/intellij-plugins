// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.codeInsight.FileModificationService;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveProcessorEx;
import com.intellij.lang.javascript.psi.resolve.ResolveProcessor;
import com.intellij.lang.javascript.validation.JSFunctionCollector;
import com.intellij.lang.javascript.validation.fixes.BaseCreateMembersFix;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveState;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.function.Predicate;

/**
 * Overrides the methods of the superclasses in ActionScript and MXML files.
 */
public class ActionScriptOverrideMethodsHandler extends JavaScriptOverrideMethodsHandler {
  @Override
  protected BaseCreateMembersFix createFix(PsiElement clazz) {
    return new ActionScriptOverrideMethodsFix((JSClass)clazz);
  }

  @Override
  protected void collectCandidates(PsiElement clazz, Collection<JSChooserElementNode> candidates) {
    for (JSFunction function : collectFunctionsToOverride((JSClass)clazz)) {
      candidates.add(new JSNamedElementNode(function));
    }
  }

  /**
   * The ActionScript version of {@link com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil#collectFunctionsToOverride}.
   * It skips the functions that are not accessible from the package of the class.
   */
  private static Collection<JSFunction> collectFunctionsToOverride(@NotNull JSClass clazz) {
    if (clazz.isInterface()) return Collections.emptyList();
    JSFunctionCollector collector = null;
    Predicate<JSFunction> functionFilter = function -> {
      JSAttributeList attributeList = function.getAttributeList();
      if (attributeList != null &&
          (attributeList.hasModifier(JSAttributeList.ModifierType.STATIC) ||
           attributeList.hasModifier(JSAttributeList.ModifierType.FINAL) ||
           attributeList.getAccessType() == JSAttributeList.AccessType.PRIVATE)) {
        return false;
      }
      return ActionScriptResolveUtil.isAccessibleFromCurrentActionScriptPackage(function, clazz);
    };

    for (JSClass superClazz : clazz.getSuperClasses()) {
      collector = JSFunctionCollector.collectAllVisibleClassFunctions(superClazz, collector, functionFilter);
    }

    JSFunctionCollector functionsToOverride = collector;
    JSResolveProcessorEx collectOwnFunctions = new ResolveProcessor(null, clazz) {
      @Override
      public boolean execute(@NotNull PsiElement element, @NotNull ResolveState state) {
        if (element instanceof JSFunction function) {
          if (function.isConstructor() || functionsToOverride == null) return true;
          functionsToOverride.removeFunctionByNameAndKind(function.getName(), function.getKind());
        }
        return true;
      }
    };
    collectOwnFunctions.setToProcessMembers(true);
    collectOwnFunctions.setToProcessHierarchy(false);
    collectOwnFunctions.setLocalResolve(true);

    clazz.processDeclarations(collectOwnFunctions, ResolveState.initial(), clazz, clazz);
    return functionsToOverride != null ? functionsToOverride.getFunctions() : Collections.emptyList();
  }

  @Override
  public void invoke(@NotNull Project project, @NotNull Editor editor, @NotNull PsiFile psiFile) {
    if (!FileModificationService.getInstance().prepareFileForWrite(psiFile)) return;
    PsiElement jsClass = ActionScriptGenerateUtil.findClassOrObjectLiteral(psiFile, editor);
    if (jsClass == null) return;
    invokeOnElement(editor, jsClass, psiFile);
  }

  @Override
  public boolean isValidFor(Editor editor, PsiFile file) {
    return isValidForTarget(ActionScriptGenerateUtil.findClassOrObjectLiteral(file, editor));
  }
}
