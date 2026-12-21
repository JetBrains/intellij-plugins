package com.intellij.lang.actionscript.types;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.actionscript.psi.impl.ActionScriptFunctionImpl;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunctionDeclarationElementType;
import com.intellij.lang.javascript.psi.JSFunctionElementTypeBase;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.psi.PsiElement;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * @author Konstantin.Ulitin
 */
public final class ActionScriptFunctionElementType extends JSFunctionElementTypeBase<ActionScriptFunctionImpl>
  implements JSFunctionDeclarationElementType {
  public ActionScriptFunctionElementType() {
    super("ACTIONSCRIPT_FUNCTION");
  }

  @Override
  public @Nullable PsiElement construct(@NotNull ASTNode node) {
    return new ActionScriptFunctionImpl(node);
  }

  @Override
  public boolean shouldIndexSymbol(@NotNull ActionScriptFunctionImpl psi) {
    final IElementType type = psi.getIElementType();
    if (!ActionScriptTokenSets.FUNCTION_DECLARATIONS.contains(type)) return false;
    final PsiElement parent = psi.getParent();
    return parent instanceof JSFile || parent instanceof JSPackageStatement || psi.isConstructor() || parent instanceof JSClass;
  }
}
