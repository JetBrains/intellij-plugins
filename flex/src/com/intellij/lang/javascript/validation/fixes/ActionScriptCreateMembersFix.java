// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Ref;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.containers.MultiMap;
import org.jetbrains.annotations.Nullable;

/**
 * The base class of the fixes that add members to an ActionScript class.
 */
public abstract class ActionScriptCreateMembersFix<T extends JSElement> extends BaseCreateMembersFix<T> {
  protected ActionScriptCreateMembersFix(@Nullable PsiElement jsClass) {
    super(jsClass);
  }

  @Override
  protected void evalAnchor(@Nullable Editor editor, PsiFile file) {
    anchor = ActionScriptCreateMembersUtil.evalAnchor(myJsClass, editor, file);
  }

  @Override
  public PsiElement doAddOneMethod(Project project, String functionText, PsiElement anchor) throws IncorrectOperationException {
    assert myJsClass != null;
    return ActionScriptCreateMembersUtil.addOneMethodToClass(myJsClass, project, functionText, anchor);
  }

  @Override
  protected String getAttributeListText(T fun, @Nullable MultiMap<String, String> types) {
    Ref<PsiElement> anchorRef = Ref.create(anchor);
    String result = ActionScriptCreateMembersUtil.getAttributeListText(fun, types, myJsClass, anchorRef,
                                                                       wrapper -> adjustAttributeList(wrapper, fun));
    anchor = anchorRef.get();
    return result;
  }

  @Override
  protected @Nullable String getTypeString(JSType type, T fun, @Nullable MultiMap<String, String> types) {
    Ref<PsiElement> anchorRef = Ref.create(anchor);
    String result = ActionScriptCreateMembersUtil.getTypeString(type, fun, types, myJsClass, anchorRef);
    anchor = anchorRef.get();
    return result;
  }
}
