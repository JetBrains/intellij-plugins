package com.intellij.lang.actionscript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.psi.impl.ActionScriptParameterImpl;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.types.JSParameterElementType;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ActionScriptParameterElementType extends JSParameterElementType {

  public ActionScriptParameterElementType() {
    super("ACTIONSCRIPT_PARAMETER");
  }

  @Override
  public @Nullable PsiElement construct(@NotNull ASTNode node) {
    return new ActionScriptParameterImpl(node);
  }

  @Override
  public boolean shouldIndexSymbol(@NotNull JSParameter psi) {
    return true;
  }
}
