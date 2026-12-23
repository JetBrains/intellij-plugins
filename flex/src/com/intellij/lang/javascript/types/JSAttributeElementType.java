package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSAttributeImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
*/
public final class JSAttributeElementType extends JSElementType<JSAttribute> {
  public JSAttributeElementType() {
    super("ATTRIBUTE");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new JSAttributeImpl(node);
  }
}
