// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSParameterItem;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateMembersFix;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateMembersUtil;
import com.intellij.lang.javascript.validation.fixes.BaseCreateMembersFix;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Ref;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.containers.MultiMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Generates ActionScript accessors: a setter returns {@code void}, and an accessor keeps its access modifier.
 */
final class ActionScriptAccessorsFix extends JavaScriptGenerateAccessorHandler.MyBaseCreateMethodsFix {
  private final boolean myMakeFieldPrivate;

  ActionScriptAccessorsFix(@NotNull JSGetterSetterGenerationMode mode, @NotNull JSClass jsClass, boolean makePrivate) {
    super(mode, jsClass, false, null);
    myMakeFieldPrivate = makePrivate;
  }

  @Override
  protected void fixName(JSNamedElement jsVariable) {
    super.fixName(jsVariable);
    if (myMakeFieldPrivate && jsVariable instanceof JSVariable && !(jsVariable instanceof JSParameter)) {
      ActionScriptCreateMembersUtil.setVisibility((JSVariable)jsVariable, JSAttributeList.AccessType.PRIVATE);
    }
  }

  static @NotNull BaseCreateMembersFix<JSNamedElement> createGetterAndSetterFix(@NotNull JSClass jsClass, boolean makePrivate) {
    ActionScriptAccessorsFix generateGetterFix = new ActionScriptAccessorsFix(JSGetterSetterGenerationMode.Getter, jsClass, makePrivate);
    ActionScriptAccessorsFix generateSetterFix = new ActionScriptAccessorsFix(JSGetterSetterGenerationMode.Setter, jsClass, makePrivate);
    return new ActionScriptCreateMembersFix<>(jsClass) {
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
  protected String buildParameterList(JSParameterItem[] parameterList, JSNamedElement fun, MultiMap<String, String> types) {
    String result = super.buildParameterList(parameterList, fun, types);
    // the base class adds no return type for a field without a type
    return fun instanceof JSVariable variable && variable.getJSType() == null
           ? result + ":" + buildReturnType(JSCommonTypeNames.ANY_TYPE)
           : result;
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
  protected String getAttributeListText(JSNamedElement fun, @Nullable MultiMap<String, String> types) {
    Ref<PsiElement> anchorRef = Ref.create(anchor);
    String result = ActionScriptCreateMembersUtil.getAttributeListText(fun, types, myJsClass, anchorRef,
                                                                       wrapper -> adjustAttributeList(wrapper, fun));
    anchor = anchorRef.get();
    return result;
  }

  @Override
  protected @Nullable String getTypeString(JSType type, JSNamedElement fun, @Nullable MultiMap<String, String> types) {
    Ref<PsiElement> anchorRef = Ref.create(anchor);
    String result = ActionScriptCreateMembersUtil.getTypeString(type, fun, types, myJsClass, anchorRef);
    anchor = anchorRef.get();
    return result;
  }

  @Override
  protected boolean shouldRemoveAccessModifier(@NotNull JSNamedElement function) {
    return false;
  }
}
