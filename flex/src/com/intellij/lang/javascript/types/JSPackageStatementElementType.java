package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSPackageStatementImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public final class JSPackageStatementElementType extends JSElementType<JSPackageStatement> {
  public JSPackageStatementElementType() {
    super("PACKAGE_STATEMENT");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new JSPackageStatementImpl(node);
  }
}
