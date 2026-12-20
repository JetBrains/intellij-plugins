package com.intellij.lang.actionscript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.psi.impl.ActionScriptVariableImpl;
import com.intellij.lang.javascript.types.JSVariableElementType;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Konstantin.Ulitin
 */
public final class ActionScriptVariableElementType extends JSVariableElementType {
  public ActionScriptVariableElementType() {
    super("ACTIONSCRIPT_VARIABLE");
  }

  @Override
  public @NotNull PsiElement construct(@NotNull ASTNode node) {
    return new ActionScriptVariableImpl(node);
  }
}
