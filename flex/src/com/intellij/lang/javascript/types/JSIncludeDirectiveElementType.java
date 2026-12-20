package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSIncludeDirectiveImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public final class JSIncludeDirectiveElementType extends JSElementType<JSIncludeDirective> {
  public JSIncludeDirectiveElementType() {
    super("INCLUDE_DIRECTIVE");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new JSIncludeDirectiveImpl(node);
  }
}
