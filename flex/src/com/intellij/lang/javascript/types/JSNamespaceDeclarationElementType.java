package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSNamespaceDeclarationImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public final class JSNamespaceDeclarationElementType extends JSElementType<JSNamespaceDeclaration> {
  public JSNamespaceDeclarationElementType() {
    super("NAMESPACE_DECLARATION");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new JSNamespaceDeclarationImpl(node);
  }
}
