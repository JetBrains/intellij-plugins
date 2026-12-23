package com.intellij.lang.javascript.macro;

import com.intellij.codeInsight.template.Expression;
import com.intellij.codeInsight.template.ExpressionContext;
import com.intellij.codeInsight.template.Macro;
import com.intellij.codeInsight.template.Result;
import com.intellij.codeInsight.template.TemplateContextType;
import com.intellij.codeInsight.template.TextResult;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.index.JSTypeEvaluateManager;
import com.intellij.lang.javascript.psi.ActionScriptTypeUtils;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;

public class JSComponentTypeOfMacro extends Macro {
  @Override
  public String getName() {
    return "jsComponentTypeOf";
  }

  @Override
  public String getPresentableName() {
    return JavaScriptBundle.message("macro.js.component.type.of");
  }

  @Override
  public Result calculateResult(final Expression @NotNull [] params, final ExpressionContext context) {
    if (params.length != 1) return null;
    final Result result = params[0].calculateResult(context);
    if (result == null) return null;

    final PsiElement elementFromContext = JSMacroUtil.getElementFromContext(context);
    if (elementFromContext != null) {
      final PsiFile contextPsiFile = elementFromContext.getContainingFile();
      if (contextPsiFile != null) {
        final JSExpression collectionExpression = JSPsiElementFactory.createJSExpression(result.toString(), elementFromContext);
        final PsiFile psiFile = collectionExpression.getContainingFile();
        if (psiFile != null) {
          psiFile.putUserData(JSResolveUtil.contextKey, elementFromContext);
          final String expressionType = ActionScriptResolveUtil.getQualifiedExpressionType(collectionExpression, psiFile);
          if (JSTypeEvaluateManager.isArrayType(expressionType)) {
            final String type = ActionScriptTypeUtils.getComponentType(psiFile.getProject(), expressionType);
            return new TextResult(type);
          }
        }
      }
    }

    return null;
  }

  @Override
  public boolean isAcceptableInContext(TemplateContextType context) {
    return JSMacroUtil.isJSLikeContext(context);
  }
}