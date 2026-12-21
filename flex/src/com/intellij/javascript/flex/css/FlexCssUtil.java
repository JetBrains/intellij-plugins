// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.css;

import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.module.ModuleUtilCore;
import com.intellij.psi.PsiElement;
import com.intellij.psi.search.GlobalSearchScope;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

public final class FlexCssUtil {
  private static final String STYLE_NAME_SUFFIX = "style-name";

  /**
   * MXML/CSS attribute format marker for color-typed properties. Kept in this host helper (rather than in the
   * CSS-only {@code FlexCssPropertyDescriptor}) so core code can read it without depending on the optional CSS
   * integration (WEB-78192).
   */
  public static final String COLOR_FORMAT = "Color";

  private FlexCssUtil() {
  }

  public static boolean isStyleNameProperty(@NotNull String propertyName) {
    return toClassicForm(propertyName).endsWith(STYLE_NAME_SUFFIX);
  }

  public static boolean isStyleNameMethod(@NotNull String methodName) {
    return "getStyleDeclaration".equals(methodName);
  }

  public static String toClassicForm(String propertyName) {
    StringBuilder result = new StringBuilder();
    for (int i = 0; i < propertyName.length(); i++) {
      char c = propertyName.charAt(i);
      char c1 = Character.toLowerCase(c);
      if (c1 != c && !result.isEmpty()) {
        result.append('-');
      }
      result.append(c1);
    }
    return result.toString();
  }

  public static boolean inQuotes(String text) {
    return text != null && text.length() >= 2 && text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"';
  }

  public static void collectAllIncludes(PsiElement element, Set<? super String> result) {
    if (element instanceof JSClass) {
      for (PsiElement elt : JSResolveUtil.getStubbedChildren(element.getParent(), ActionScriptTokenSets.OUR_STUBBED_FILTER)) {
        if (elt == element) break;
        if (elt instanceof JSIncludeDirective) {
          String text = ((JSIncludeDirective)elt).getIncludeText();
          if (text != null) result.add(text);
        }
      }
    }

    for (PsiElement elt : JSResolveUtil.getStubbedChildren(element, ActionScriptTokenSets.OUR_STUBBED_FILTER)) {
      if (elt instanceof JSIncludeDirective) {
        String text = ((JSIncludeDirective)elt).getIncludeText();
        if (text != null) result.add(text);
      }
      else if (elt instanceof JSAttributeList || elt instanceof JSAttributeListOwner) {
        collectAllIncludes(elt, result);
      }
    }
  }

  public static GlobalSearchScope getResolveScope(PsiElement context) {
    Module module = ModuleUtilCore.findModuleForPsiElement(context);
    GlobalSearchScope scope = module != null ? module.getModuleWithDependenciesAndLibrariesScope(false) : context.getResolveScope();
    return FlexStylesIndexableSetContributor.enlarge(scope);
  }
}
