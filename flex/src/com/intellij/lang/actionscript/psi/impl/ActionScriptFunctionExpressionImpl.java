package com.intellij.lang.actionscript.psi.impl;


import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.documentation.JSDocumentationUtils;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.impl.JSFunctionExpressionImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.stubs.JSFunctionExpressionStub;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ActionScriptFunctionExpressionImpl extends JSFunctionExpressionImpl<JSFunctionExpressionStub<?>> {

  public ActionScriptFunctionExpressionImpl(ASTNode node) {
    super(node);
  }

  public ActionScriptFunctionExpressionImpl(JSFunctionExpressionStub stub,
                                            IElementType type) {
    super(stub, type);
  }

  @Override
  protected boolean processOuterDeclarations(@NotNull PsiScopeProcessor processor,
                                             @NotNull ResolveState state,
                                             @NotNull PsiElement place) {
    if (ActionScriptResolveUtil.checkProcessFunctionPreconditions(this, processor, state, place)) {
      return true;
    }

    return super.processOuterDeclarations(processor, state, place);
  }

  @Override
  public PsiElement getReturnTypeElement() {
    return ActionScriptPsiImplUtil.getTypeElementFromDeclaration(this);
  }

  @Override
  public boolean isDeprecated() {
    JSFunctionExpressionStub<?> stub = getGreenStub();
    if (stub != null) return stub.isDeprecated();

    if (ActionScriptPsiImplUtil.isDeprecatedFromAttribute(this)) return true;
    return JSDocumentationUtils.calculateDeprecated(this);
  }

  @Override
  protected @Nullable JSType getReturnTypeFromDeclaration() {
    return null;
  }
}
