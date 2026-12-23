// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.util.InspectionMessage;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import com.intellij.modcommand.ActionContext;
import com.intellij.modcommand.ModPsiUpdater;
import com.intellij.modcommand.Presentation;
import com.intellij.modcommand.PsiUpdateModCommandAction;
import com.intellij.openapi.util.NlsSafe;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The text of the {@code [Deprecated]} metadata tag of a declaration.
 *
 * @param replacement the expression to use instead of the declaration
 */
record ActionScriptDeprecation(@InspectionMessage @NotNull String message, @NlsSafe @Nullable String replacement) {
  static final String TOOL_ID = "JSDeprecatedSymbols";

  /**
   * Returns null if the declaration is not deprecated, or its metadata tag has no text.
   */
  static @Nullable ActionScriptDeprecation find(@NotNull JSReferenceExpression reference) {
    if (!(reference.resolve() instanceof JSAttributeListOwner declaration)) return null;
    JSAttributeList attributeList = declaration.getAttributeList();
    JSAttribute attribute = ActionScriptPsiImplUtil.findAttributeByName(attributeList, "Deprecated");
    if (attribute == null) return null;

    String since = getValue(attribute, "since");
    String replacement = getValue(attribute, "replacement");
    if (since != null || replacement != null) {
      return new ActionScriptDeprecation(JavaScriptBundle.message("javascript.deprecated.symbol.used.name.message2",
                                                                  since != null ? since : "unknown",
                                                                  replacement != null ? replacement : "unknown"), replacement);
    }
    @NlsSafe String message = getValue(attribute, "message");
    return StringUtil.isEmptyOrSpaces(message) ? null : new ActionScriptDeprecation(message, null);
  }

  private static @Nullable String getValue(@NotNull JSAttribute attribute, @NotNull String name) {
    JSAttributeNameValuePair pair = attribute.getValueByName(name);
    return pair != null ? pair.getSimpleValue() : null;
  }

  LocalQuickFix @NotNull [] createFixes(@NotNull JSReferenceExpression reference) {
    return replacement == null ? LocalQuickFix.EMPTY_ARRAY
                               : new LocalQuickFix[]{LocalQuickFix.from(new ReplaceDeprecatedFix(reference, replacement))};
  }

  private static final class ReplaceDeprecatedFix extends PsiUpdateModCommandAction<JSReferenceExpression> {
    private final @NlsSafe String myReplacement;

    private ReplaceDeprecatedFix(@NotNull JSReferenceExpression reference, @NotNull String replacement) {
      super(reference);
      myReplacement = replacement;
    }

    @Override
    public @NotNull String getFamilyName() {
      return JavaScriptBundle.message("javascript.deprecated.symbol.replace.fix.family");
    }

    @Override
    protected @NotNull Presentation getPresentation(@NotNull ActionContext context, @NotNull JSReferenceExpression reference) {
      return Presentation.of(JavaScriptBundle.message("javascript.deprecated.symbol.replace.fix", myReplacement));
    }

    @Override
    protected void invoke(@NotNull ActionContext context, @NotNull JSReferenceExpression reference, @NotNull ModPsiUpdater updater) {
      PsiElement toReplace = reference.getParent() instanceof JSCallExpression call ? call : reference;
      toReplace.replace(JSPsiElementFactory.createJSExpression(myReplacement, toReplace));
    }
  }
}
