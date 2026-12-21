package com.intellij.lang.actionscript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.psi.impl.ActionScriptFunctionExpressionImpl;
import com.intellij.lang.javascript.types.JSExpressionElementType;
import com.intellij.lang.javascript.types.JSFunctionExpressionElementType;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;


public final class ActionScriptFunctionExpressionElementType extends JSFunctionExpressionElementType implements JSExpressionElementType {

  public ActionScriptFunctionExpressionElementType() {
    super("ACTIONSCRIPT_FUNCTION_EXPRESSION");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new ActionScriptFunctionExpressionImpl(node);
  }
}
