package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptAttributeListImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

public final class ActionScriptAttributeListElementType extends JSAttributeListElementType {
  public ActionScriptAttributeListElementType() {
    super("ACTIONSCRIPT_ATTRIBUTE_LIST");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new ActionScriptAttributeListImpl(node);
  }
}
