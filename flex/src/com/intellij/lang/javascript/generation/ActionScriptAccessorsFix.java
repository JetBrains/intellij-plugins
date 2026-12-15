// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.validation.fixes.BaseCreateMembersFix;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiFile;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;

/**
 * Generates ActionScript accessors: a setter returns {@code void}, and an accessor keeps its access modifier.
 */
final class ActionScriptAccessorsFix extends JavaScriptGenerateAccessorHandler.MyBaseCreateMethodsFix {
  ActionScriptAccessorsFix(@NotNull JSGetterSetterGenerationMode mode, @NotNull JSClass jsClass, boolean makePrivate) {
    super(mode, jsClass, makePrivate, null);
  }

  static @NotNull BaseCreateMembersFix<JSNamedElement> createGetterAndSetterFix(@NotNull JSClass jsClass, boolean makePrivate) {
    ActionScriptAccessorsFix generateGetterFix = new ActionScriptAccessorsFix(JSGetterSetterGenerationMode.Getter, jsClass, makePrivate);
    ActionScriptAccessorsFix generateSetterFix = new ActionScriptAccessorsFix(JSGetterSetterGenerationMode.Setter, jsClass, makePrivate);
    return new BaseCreateMembersFix<>(jsClass) {
      @Override
      public void invoke(final @NotNull Project project, final Editor editor, final PsiFile file) throws IncorrectOperationException {
        evalAnchor(editor, file);

        for (JSNamedElement e : getElementsToProcess()) {
          generateGetterFix.fixName(e);
          anchor = doAddOneMethod(project, generateGetterFix.buildFunctionText(e, null), anchor);
          anchor = doAddOneMethod(project, generateSetterFix.buildFunctionText(e, null), anchor);
        }
      }
    };
  }

  @Override
  protected String buildReturnType(final String typeString) {
    if (myMode == JSGetterSetterGenerationMode.Setter) return "void";
    return super.buildReturnType(typeString);
  }

  @Override
  protected boolean shouldRemoveAccessModifier(@NotNull JSNamedElement function) {
    return false;
  }
}
