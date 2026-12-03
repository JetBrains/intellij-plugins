package com.intellij.lang.javascript.generation;

import com.intellij.lang.javascript.formatter.JSFormatterUtil;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.JSClassResolver;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

public final class ActionScriptEventDispatchUtils {
  public static boolean isEventDispatcher(final JSClass jsClass) {
    PsiElement eventClass = JSClassResolver.findClassFromNamespace("flash.events.IEventDispatcher", jsClass);

    if (!(eventClass instanceof JSClass)) return false;
    if (JSInheritanceUtil.isParentClass(jsClass, (JSClass)eventClass)) {
      return true;
    }
    return false;
  }

  public static @NotNull EventBinder createTestEventBinder(final JSClass jsClass) {
    final boolean isEventDispatcher = isEventDispatcher(jsClass);

    return new EventBinder() {
      @Override
      public boolean isBindEvent() {
        return isEventDispatcher;
      }

      @Override
      public String getEventName(final String parameterName) {
        return JSFormatterUtil.transformVarNameToAccessorName(parameterName, jsClass) + "Changed";
      }

      @Override
      public boolean isCreateEventConstant() {
        return isEventDispatcher;
      }

      @Override
      public String getEventConstantName(final String parameterName) {
        return StringUtil.toUpperCase(JSFormatterUtil.transformVarNameToAccessorName(parameterName, jsClass)) + "_CHANGED_EVENT";
      }
    };
  }

}
