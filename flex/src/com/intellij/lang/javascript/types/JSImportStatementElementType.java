package com.intellij.lang.javascript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSImportStatementImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public final class JSImportStatementElementType extends JSElementType<JSImportStatement> {
  public JSImportStatementElementType() {
    super("IMPORT_STATEMENT");
  }

  @Override
  public PsiElement construct(@NotNull ASTNode node) {
    return new JSImportStatementImpl(node);
  }
}
