package com.intellij.lang.actionscript.psi.stubs;

import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.stubs.JSParameterStub;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ActionScriptParameterStub extends JSParameterStub {
  boolean isFromStubDumper();

  boolean isOptionalFromStubDumper();

  boolean isTypeRestFromStubDumper();

  @Nullable JSType getTypeFromStubDumper(@NotNull PsiElement sourceElement);

  @Nullable String getInitializerFromStubDumper();
}
