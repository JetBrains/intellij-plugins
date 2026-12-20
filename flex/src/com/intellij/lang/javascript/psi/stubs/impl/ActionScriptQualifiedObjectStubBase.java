// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.psi.stubs.impl;

import com.intellij.lang.javascript.types.JSPackageStatementElementType;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.tree.IFileElementType;

public final class ActionScriptQualifiedObjectStubBase {
  private ActionScriptQualifiedObjectStubBase() {
  }

  public static boolean isUnderPackageOrUnderFile(StubElement stub) {
    final StubElement parentStub = stub.getParentStub();
    if (parentStub == null) return false;
    final IElementType stubType = parentStub.getElementType();

    if (stubType instanceof JSPackageStatementElementType || stubType == null || stubType instanceof IFileElementType) {
      return true;
    }
    return false;
  }
}
