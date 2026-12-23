// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex;

import com.intellij.javascript.flex.refactoring.RenameMoveUtils;
import com.intellij.lang.javascript.findUsages.JSSuperMemberUtil;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSPsiElementBase;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.openapi.editor.Editor;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.search.SearchScope;
import com.intellij.refactoring.RefactoringBundle;
import com.intellij.refactoring.listeners.RefactoringElementListener;
import com.intellij.refactoring.rename.DelegatingHeadlessRenamePsiElementProcessor;
import com.intellij.refactoring.rename.RenamePsiElementProcessor;
import com.intellij.usageView.UsageInfo;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.Processor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * @author Maxim.Mossienko
 */
public final class FlexRenameHandler extends RenamePsiElementProcessor implements DelegatingHeadlessRenamePsiElementProcessor {
  @Override
  public boolean canProcessElement(final @NotNull PsiElement element) {
    return (element instanceof JSFunction function && !function.isConstructor() || element instanceof JSFile) &&
           ActionScriptDialectDetector.isActionScript(element.getContainingFile());
  }

  @Override
  public void renameElement(final @NotNull PsiElement element,
                            final @NotNull String newName,
                            final UsageInfo @NotNull [] usages,
                            @Nullable RefactoringElementListener listener) throws IncorrectOperationException {
    super.renameElement(element, newName, usages, listener);
    if (element instanceof JSFile) {
      // rename invalidates file, so we need to get actual one
      PsiFile file = element.getManager().findFile(element.getContainingFile().getVirtualFile());
      if (file instanceof JSFile) RenameMoveUtils.updateFileWithChangedName((JSFile)file);
    }
  }

  @Override
  public PsiElement substituteElementToRename(final @NotNull PsiElement element, final Editor editor) {
    return substituteElementToRename(element, editor, true);
  }

  @Override
  public @Nullable PsiElement substituteElementToRenameHeadless(@NotNull PsiElement element) {
    return substituteElementToRename(element, null, false);
  }

  /**
   * @param askUser false takes the default answer, the super method, for a rename with no user
   */
  private PsiElement substituteElementToRename(@NotNull PsiElement element, @Nullable Editor editor, boolean askUser) {
    if (element instanceof JSFunction function) {
      // a method without the override modifier does not override a method of a class, but it can implement a method of an interface
      if (!isOverride(function) && JSInheritanceUtil.findImplementedMethods(function).isEmpty()) return element;
      return JSSuperMemberUtil.checkSuperMember((JSFunction)element, RefactoringBundle.message("rename.title"),
                                                RefactoringBundle.message("to.rename"), askUser);
    }
    return super.substituteElementToRename(element, editor);
  }

  @Override
  public void prepareRenaming(final @NotNull PsiElement element,
                              final @NotNull String newName,
                              final @NotNull Map<PsiElement, String> allRenames,
                              final @NotNull SearchScope scope) {
    if (!(element instanceof JSFunction)) {
      return;
    }

    JSInheritanceUtil.iterateMembersDown((JSFunction)element, new Processor<>() {
      // synchronized to protect the map
      @Override
      public synchronized boolean process(JSPsiElementBase member) {
        if (member instanceof JSFunction) allRenames.put(member, newName);
        return true;
      }
    }, true); // check override modifier to keep consistency with current logic
  }

  private static boolean isOverride(@NotNull JSFunction function) {
    JSAttributeList attributeList = function.getAttributeList();
    return attributeList != null && attributeList.hasModifier(JSAttributeList.ModifierType.OVERRIDE);
  }
}
