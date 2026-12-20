// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.psi;

import com.intellij.lang.javascript.psi.types.JSGenericTypeImpl;
import com.intellij.lang.javascript.psi.types.JSNamedType;
import org.jetbrains.annotations.Nullable;

public final class ActionScriptTypeUtils {
  private ActionScriptTypeUtils() {
  }

  public static boolean isActionScriptVectorType(@Nullable JSType type) {
    if (type == null || type.getSource().isTypeScript()) {
      return false;
    }


    return JSCommonTypeNames.VECTOR_CLASS_NAME.equals(JSTypeUtils.getQualifiedNameMatchingType(type, false));
  }

  public static boolean isGenericActionScriptVectorType(@Nullable JSType type) {
    if (type == null) return false;
    if (type instanceof JSGenericTypeImpl genericType && type.getSource().isEcma()) {
      return JSNamedType.isNamedTypeWithName(genericType.getType(), JSCommonTypeNames.VECTOR_CLASS_NAME) &&
             genericType.getArguments().size() == 1;
    }
    return false;
  }
}
