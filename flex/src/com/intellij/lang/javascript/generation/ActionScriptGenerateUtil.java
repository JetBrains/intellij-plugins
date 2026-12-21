// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.lang.javascript.JavascriptLanguage;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.openapi.editor.Editor;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Finds the class to generate the members in, also in MXML files.
 */
public final class ActionScriptGenerateUtil {
  private ActionScriptGenerateUtil() {
  }

  /**
   * The ActionScript version of {@link BaseJSGenerateHandler#findClassOrObjectLiteral}.
   * In an MXML file, it returns the class of the MXML file.
   */
  public static @Nullable PsiElement findClassOrObjectLiteral(@NotNull PsiFile file, @NotNull Editor editor) {
    if (file instanceof XmlFile && FlexSupportLoader.isFlexMxmFile(file)) {
      return XmlBackedJSClassFactory.getXmlBackedClass((XmlFile)file);
    }

    PsiElement at = file.findElementAt(editor.getCaretModel().getOffset());
    if (at instanceof PsiWhiteSpace || at instanceof PsiComment) {
      at = PsiTreeUtil.findFirstParent(at, el -> !(el instanceof PsiWhiteSpace || el instanceof PsiComment));
    }
    if (at == null || !at.getLanguage().isKindOf(JavascriptLanguage.INSTANCE)) {
      return null;
    }

    JSClass clazz = PsiTreeUtil.getParentOfType(at, JSClass.class, false);
    if (clazz == null) {
      PsiElement element = ActionScriptResolveUtil.getClassReferenceForXmlFromContext(at.getContainingFile());
      if (element instanceof JSClass) clazz = (JSClass)element;
    }
    else if (JSResolveUtil.isArtificialClassUsedForReferenceList(clazz)) {
      PsiElement context = InjectedLanguageManager.getInstance(file.getProject()).getInjectionHost(clazz);
      if (context != null && context.getContainingFile() instanceof XmlFile) {
        clazz = XmlBackedJSClassFactory.getXmlBackedClass((XmlFile)context.getContainingFile());
      }
      else {
        clazz = null;
      }
    }

    if (clazz == null) {
      JSObjectLiteralExpression literalExpression = PsiTreeUtil.getParentOfType(at, JSObjectLiteralExpression.class, false);
      if (literalExpression != null) {
        return literalExpression;
      }
    }

    return clazz;
  }
}
