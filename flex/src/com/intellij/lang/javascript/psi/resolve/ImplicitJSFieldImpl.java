package com.intellij.lang.javascript.psi.resolve;


import com.intellij.lang.javascript.psi.JSField;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

public final class ImplicitJSFieldImpl extends ImplicitJSVariableImpl implements JSField {

  public ImplicitJSFieldImpl(String name,
                             String type,
                             JSAttributeList.AccessType accessType,
                             @NotNull PsiElement parent) {
    super(name, type, accessType, parent);
  }
}
