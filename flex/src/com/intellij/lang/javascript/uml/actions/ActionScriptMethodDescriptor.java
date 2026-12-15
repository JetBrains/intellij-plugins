// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.uml.actions;

import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.refactoring.changeSignature.JSMethodDescriptor;
import org.jetbrains.annotations.NotNull;

/**
 * Describes an ActionScript method for {@link JSCreateMethodDialog}: it has a visibility, a return type and parameter initializers.
 */
final class ActionScriptMethodDescriptor extends JSMethodDescriptor {
  ActionScriptMethodDescriptor(@NotNull JSFunction method, boolean forceConstructor) {
    super(method, forceConstructor);
  }

  @Override
  public @NotNull String getVisibility() {
    return getVisibilityImpl(JSAttributeList.AccessType.PACKAGE_LOCAL);
  }

  @Override
  public boolean canChangeVisibility() {
    return canChangeVisibilityImpl();
  }

  @Override
  public boolean resolveTypes() {
    return true;
  }

  @Override
  public @NotNull ReadWriteOption canChangeReturnType() {
    if (isConstructor()) {
      return ReadWriteOption.None;
    }
    if (getMethod().isSetProperty()) {
      return ReadWriteOption.Read;
    }
    return ReadWriteOption.ReadWrite;
  }

  @Override
  protected boolean canHaveOptional() {
    return false;
  }

  @Override
  protected boolean canHaveInitializers() {
    return true;
  }
}
