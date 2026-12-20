package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptClassImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
*/
public final class ActionScriptClassElementType extends JSClassElementTypeBase<JSClass> {
  public ActionScriptClassElementType() {
    super("ACTIONSCRIPT_CLASS");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new ActionScriptClassImpl(node);
  }
}
