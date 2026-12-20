package com.intellij.lang.actionscript.psi.stubs;

import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.stubs.JSVariableStub;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ActionScriptVariableStub extends JSVariableStub<JSVariable> {
  boolean hasQualifiedName();

  boolean isFromStubDumper();

  @Nullable JSType getTypeFromStubDumper(@NotNull PsiElement sourceElement);

  @Nullable String getInitializerFromStubDumper();
}
