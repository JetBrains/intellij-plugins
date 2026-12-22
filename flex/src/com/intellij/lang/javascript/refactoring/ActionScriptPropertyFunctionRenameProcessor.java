// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.refactoring;

import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.psi.PsiElement;
import com.intellij.refactoring.rename.DelegatingHeadlessRenamePsiElementProcessor;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public final class ActionScriptPropertyFunctionRenameProcessor extends JSDefaultRenameProcessor
  implements DelegatingHeadlessRenamePsiElementProcessor {
  @Override
  public boolean canProcessElement(@NotNull PsiElement element) {
    return ActionScriptDialectDetector.isActionScript(element)
           && (element instanceof JSVariable ||
               JSGetterSetterRenameUtil.isGetterSetterFunction(element));
  }

  @Override
  public void prepareRenaming(@NotNull PsiElement element, final @NotNull String newName, final @NotNull Map<PsiElement, String> allRenames) {
    JSClass containingClass = JSUtils.getMemberContainingClass(element);
    if (containingClass != null) {
      allRenames.putAll(JSGetterSetterRenameUtil.getRelatedElementsInClass(element, containingClass, newName));
      if (element instanceof JSVariable){
        String name = ((JSVariable)element).getName();
        JSResolveUtil.processHierarchy(containingClass, aClass -> {
          if (!aClass.isInterface()) return true;
          final JSFunction getter = aClass.findFunctionByNameAndKind(name, JSFunction.FunctionKind.GETTER);
          if (getter != null) allRenames.put(getter, newName);
          final JSFunction setter = aClass.findFunctionByNameAndKind(name, JSFunction.FunctionKind.SETTER);
          if (setter != null) allRenames.put(setter, newName);
          return true;
        }, true);
      }
    }
  }
}
