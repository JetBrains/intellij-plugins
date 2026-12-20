package com.intellij.lang.javascript.generation;

import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSClassResolver;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.psi.PsiElement;

public final class ActionScriptEventDispatchUtils {
  public static boolean isEventDispatcher(final JSClass jsClass) {
    PsiElement eventClass = ActionScriptResolveUtil.findClassFromNamespace("flash.events.IEventDispatcher", jsClass);

    if (!(eventClass instanceof JSClass)) return false;
    if (JSInheritanceUtil.isParentClass(jsClass, (JSClass)eventClass)) {
      return true;
    }
    return false;
  }
}
