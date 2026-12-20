package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSUseNamespaceDirective;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSUseNamespaceDirectiveImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
*/
public final class JSUseNamespaceDirectiveType extends JSElementType<JSUseNamespaceDirective> {
  public JSUseNamespaceDirectiveType() {
    super("USE_NAMESPACE_DIRECTIVE");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new JSUseNamespaceDirectiveImpl(node);
  }
}
