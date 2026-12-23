// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.psi;

import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSAnyType;
import com.intellij.lang.javascript.psi.types.JSGenericTypeImpl;
import com.intellij.lang.javascript.psi.types.JSNamedType;
import com.intellij.lang.javascript.psi.types.JSTypeParser;
import com.intellij.lang.javascript.psi.types.JSTypeSource;
import com.intellij.lang.javascript.types.TypeFromUsageDetector;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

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

  /**
   * The ActionScript variant of {@link TypeFromUsageDetector#detectTypeFromUsage}.
   * The type of an initialized declaration is the type of its initializer, and a function with no detected return type returns {@code *}.
   */
  public static @Nullable JSType detectTypeFromUsage(@NotNull PsiElement parent) {
    if (parent instanceof JSInitializerOwner initializerOwner) {
      JSExpression initializer = initializerOwner.getInitializer();
      if (initializer != null) {
        return JSResolveUtil.getExpressionJSType(initializer);
      }
    }
    JSType type = TypeFromUsageDetector.detectTypeFromUsage(parent);
    if (type == null && parent instanceof JSFunction) {
      return JSAnyType.get(parent);
    }
    return type;
  }

  /** @deprecated use JSTypeUtils#getComponentType */
  @Deprecated
  public static String getComponentType(@NotNull Project project, String s) {
    if (s.endsWith("[]")) {
      return s.substring(0, s.length() - 2);
    }
    else if (s.startsWith("...")) {
      return s.substring(3);
    }
    else {
      int i = s.indexOf('[');
      if (i != -1) {
        return s.substring(i + 1);
      }
      else if (s.indexOf('<') != -1 && (s.startsWith("Vector") || s.startsWith("Array") || s.startsWith("Object"))) {
        final JSType type = new JSTypeParser(project, s, JSTypeSource.EMPTY).parse();
        if (type instanceof JSGenericTypeImpl genericType) {
          final List<JSType> genericArguments = genericType.getArguments();
          final JSType lastGenericType = genericArguments.get(genericArguments.size() - 1);
          return lastGenericType.getResolvedTypeText();
        }
      }
    }
    return s;
  }
}
