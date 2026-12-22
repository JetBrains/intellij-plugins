/*
 * @author max
 */
package com.intellij.lang.javascript.generation;

import com.intellij.codeInsight.CodeInsightBundle;
import com.intellij.featureStatistics.ProductivityFeatureNames;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.validation.ActionScriptImplementedMethodProcessor;
import com.intellij.lang.javascript.validation.fixes.BaseCreateMembersFix;
import com.intellij.lang.javascript.validation.fixes.ActionScriptImplementMethodsFix;
import com.intellij.openapi.util.NlsContexts;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * as only
 */
public class JavaScriptImplementMethodsHandlerForFlex extends ActionScriptBaseJSGenerateHandler {
  @Override
  protected void collectCandidates(final PsiElement clazz, final Collection<JSChooserElementNode> candidates) {
    for(JSFunction fun: ActionScriptImplementedMethodProcessor.collectFunctionsToImplement((JSClass)clazz)) {
      candidates.add(new JSNamedElementNode(fun));
    }
  }

  @Override
  protected @NlsContexts.DialogTitle @Nullable String getTitle() {
    return CodeInsightBundle.message("methods.to.implement.chooser.title");
  }

  @Override
  protected @NotNull String getNoCandidatesMessage() {
    return JavaScriptBundle.message("no.methods.to.implement");
  }

  @Override
  protected BaseCreateMembersFix createFix(final PsiElement clazz) {
    return new ActionScriptImplementMethodsFix((JSClass)clazz);
  }


  @Override
  protected boolean isValidForTarget(PsiElement jsClass) {
    return jsClass instanceof JSClass && !((JSClass)jsClass).isInterface() && ActionScriptDialectDetector.isActionScript(jsClass);
  }

  @Override
  protected String getProductivityFeatureId() {
    return ProductivityFeatureNames.CODEASSISTS_OVERRIDE_IMPLEMENT;
  }
}