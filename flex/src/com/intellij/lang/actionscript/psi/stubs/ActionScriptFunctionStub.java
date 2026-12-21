package com.intellij.lang.actionscript.psi.stubs;

import com.intellij.lang.actionscript.psi.impl.ActionScriptFunctionImpl;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.stubs.JSFunctionStub;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ActionScriptFunctionStub extends JSFunctionStub<ActionScriptFunctionImpl> {
  boolean hasQualifiedName();

  boolean isFromStubDumper();

  @Nullable JSType getStubDumperReturnType(@NotNull PsiElement sourceElement);

  /**
   * Returns the return type that the source code of the function declares, or {@code null} if it declares no return type.
   */
  @Nullable JSType getDeclaredReturnType(@NotNull PsiElement sourceElement);
}
