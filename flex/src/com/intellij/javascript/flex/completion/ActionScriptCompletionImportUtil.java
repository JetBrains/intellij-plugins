// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.codeInsight.completion.InsertionContext;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;

public final class ActionScriptCompletionImportUtil {
  private ActionScriptCompletionImportUtil() {
  }

  /**
   * Imports the completed ActionScript element after the insertion of its lookup element.
   */
  public static void addImportAfterCompletion(@NotNull InsertionContext context,
                                              int offsetToImport,
                                              @NotNull PsiElement elementAtOffset,
                                              @NotNull PsiElement element) {
    PsiElement elementForQNameImport = element;
    String qNameToImport = null;
    JSReferenceExpression contextExpr = PsiTreeUtil.getParentOfType(elementAtOffset, JSReferenceExpression.class);

    if (elementForQNameImport instanceof JSAttributeListOwner) {
      final JSAttributeList attributeList = ((JSAttributeListOwner)elementForQNameImport).getAttributeList();

      if (elementForQNameImport instanceof JSVariable &&
          attributeList != null &&
          attributeList.hasModifier(JSAttributeList.ModifierType.STATIC)) {
        final JSClass clazz = JSUtils.getMemberContainingClass(elementForQNameImport);
        // smart completion of event type (at least)
        if (clazz != null) {
          JSClass contextClass = JSResolveUtil.getClassOfContext(elementAtOffset);
          if (contextClass == null || !JSInheritanceUtil.isParentClass(contextClass, clazz, false)) {
            elementForQNameImport = clazz;
            contextExpr = updateContextExpr(contextExpr);
            offsetToImport = contextExpr != null ? contextExpr.getTextRange().getStartOffset() : 0;
          }
        }
      }

      String qName = ((JSQualifiedNamedElement)elementForQNameImport).getQualifiedName();
      if (contextExpr != null && qName != null && StringUtil.isNotEmpty(StringUtil.getPackageName(qName))) {
        qNameToImport = qName;
      }
    }
    if (qNameToImport != null) {
      PsiDocumentManager.getInstance(context.getProject()).commitDocument(context.getEditor().getDocument());
      PsiElement elementToImportAt = context.getFile().findElementAt(offsetToImport);
      if (elementToImportAt != null) {
        ImportUtils.doImport(elementToImportAt, qNameToImport, true);
      }
    }
  }

  private static JSReferenceExpression updateContextExpr(JSReferenceExpression contextExpr) {
    final PsiElement contextExprParent = contextExpr != null ? contextExpr.getQualifier() : null;

    if (contextExprParent instanceof JSReferenceExpression) {
      contextExpr = (JSReferenceExpression)contextExprParent;
    }
    return contextExpr;
  }
}
