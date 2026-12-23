package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSAttributeNameValuePairImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public final class JSAttributeNameValuePairType extends JSElementType<JSAttributeNameValuePair> {
  public JSAttributeNameValuePairType() {
    super("ATTRIBUTE_NAME_VALUE_PAIR");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new JSAttributeNameValuePairImpl(node);
  }
}
