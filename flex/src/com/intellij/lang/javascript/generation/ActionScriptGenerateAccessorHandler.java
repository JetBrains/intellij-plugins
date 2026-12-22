// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.codeInsight.FileModificationService;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.validation.fixes.BaseCreateMembersFix;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Ref;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Generates the ActionScript accessors of the create accessor intentions.
 */
public class ActionScriptGenerateAccessorHandler extends JavaScriptGenerateAccessorHandler {
  private ActionScriptGenerateAccessorHandler(@NotNull JSGetterSetterGenerationMode mode) {
    super(mode, true);
  }

  /**
   * Creates a handler without the member chooser that generates the accessors of the element in {@code node}.
   */
  public static @NotNull JavaScriptGenerateAccessorHandler forNode(@NotNull JSGetterSetterGenerationMode mode,
                                                                   @NotNull Ref<JSNamedElementNode> node) {
    return new ActionScriptGenerateAccessorHandler(mode) {
      @Override
      protected void collectCandidates(final PsiElement clazz, final Collection<JSChooserElementNode> candidates) {
        ContainerUtil.addIfNotNull(candidates, node.get());
      }
    };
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

  static boolean isActionScriptClass(@NotNull PsiElement jsClass) {
    return jsClass instanceof XmlBackedJSClass || ActionScriptDialectDetector.isActionScript(jsClass);
  }

  @Override
  protected BaseCreateMembersFix<JSNamedElement> createFix(final PsiElement jsClass) {
    if (myMode == JSGetterSetterGenerationMode.GetterAndSetter) {
      return ActionScriptAccessorsFix.createGetterAndSetterFix((JSClass)jsClass, isMakePrivate());
    }
    return new ActionScriptAccessorsFix(myMode, (JSClass)jsClass, isMakePrivate());
  }
}
