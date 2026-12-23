// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSPsiElementBase;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackage;
import com.intellij.lang.javascript.psi.jsdoc.JSDocTagType;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSCompletionPlaceFilter;
import com.intellij.lang.javascript.psi.resolve.JSCompletionPlaceFilterProvider;
import com.intellij.lang.javascript.psi.resolve.JSDefaultPlaceFilters;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ResolveProcessor;
import com.intellij.lang.javascript.psi.types.JSAnyType;
import com.intellij.lang.javascript.psi.types.JSNamedType;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ActionScriptCompletionPlaceFilterProvider implements JSCompletionPlaceFilterProvider {

  public static final JSCompletionPlaceFilter AS_TYPE_CONTEXT = new JSCompletionPlaceFilter() {
    @Override
    public boolean isAcceptable(@NotNull JSPsiElementBase element) {
      if (AS_STRICT_TYPE_CONTEXT.isAcceptable(element)) return true;

      return !(element.getContext() instanceof JSClass) && (element instanceof JSFunction || element instanceof JSVariable);
    }
  };

  public static final JSCompletionPlaceFilter AS_STRICT_TYPE_CONTEXT = new JSCompletionPlaceFilter() {
    @Override
    public boolean isAcceptable(@NotNull JSPsiElementBase element) {
      return (element instanceof JSClass || element instanceof JSPackage) &&
             !JSCommonTypeNames.ARGUMENTS_TYPE_NAME.equals(element.getName());
    }
  };

  public static final JSCompletionPlaceFilter AS_NEW_EXPRESSION_FILTER = new JSCompletionPlaceFilter() {
    @Override
    public boolean isAcceptable(@NotNull JSPsiElementBase element) {
      if (element instanceof JSClass && ((JSClass)element).isInterface() ||
          element instanceof JSFunction &&
          element.getParent() instanceof JSClass &&
          !((JSFunction)element).isConstructor() &&
          (!((JSFunction)element).isGetProperty() || !typeCanBePresentInNew(((JSFunction)element).getReturnType()))) {
        return false;
      }
      else if (element instanceof JSVariable &&
               !typeCanBePresentInNew(((JSVariable)element).getJSType())) {
        return false;
      }
      return true;
    }

    private static boolean typeCanBePresentInNew(@Nullable JSType type) {
      if (type == null || type instanceof JSAnyType) return false;

      return JSNamedType.isNamedTypeWithName(type, "Class");
    }
  };


  @Override
  public @Nullable JSCompletionPlaceFilter forPlace(@NotNull PsiElement place) {
    if (!ActionScriptDialectDetector.isActionScript(place)) return null;

    if (place instanceof JSDocTagType) {
      return AS_TYPE_CONTEXT;
    }
    if (place instanceof JSReferenceExpression && ((JSReferenceExpression)place).getQualifier() == null) {
      if (ResolveProcessor.completeConstructorName(place)) {
        return AS_NEW_EXPRESSION_FILTER;
      }

      boolean strictTypeContext = ActionScriptResolveUtil.isExprInTypeContext((JSReferenceExpression)place);
      if (strictTypeContext) {
        return AS_STRICT_TYPE_CONTEXT;
      }
      else if (JSResolveUtil.isInPlaceWhereTypeCanBeDuringCompletion(place)) {
        return AS_TYPE_CONTEXT;
      }
      else {
        return JSDefaultPlaceFilters.ANY;
      }
    }

    return null;
  }
}
