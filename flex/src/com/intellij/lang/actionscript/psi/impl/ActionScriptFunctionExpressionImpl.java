package com.intellij.lang.actionscript.psi.impl;


import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.documentation.JSDocumentationUtils;
import com.intellij.lang.javascript.psi.JSParameterList;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.impl.JSFunctionExpressionImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ActionScriptScopeNamesCache;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ResolveProcessor;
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
  protected boolean processInnerAndBodyDeclarations(@NotNull PsiScopeProcessor processor,
                                                    @NotNull ResolveState state,
                                                    PsiElement lastParent,
                                                    @NotNull PsiElement place,
                                                    ResolveProcessor.ProcessingOptions funInternalDefsProcessingOptions) {
    if (place instanceof JSReferenceExpression) {
      boolean b = ActionScriptResolveUtil.tryResolveImports(processor, this, place);
      if (!b || ActionScriptResolveUtil.isExprInStrictTypeContext((JSReferenceExpression)place)) {
        return b;
      }
    }

    if (funInternalDefsProcessingOptions.toProcessFunctionArguments()) {
      JSParameterList parameterList = getParameterList();
      if (!processArguments(parameterList, processor, state, lastParent, place)) return false;
      if (!processImplicitArguments(processor, state)) return false;
    }

    boolean result = ActionScriptScopeNamesCache.processDeclarationsInScope(this, processor, state, lastParent, place);
    if (result) {
      processor.handleEvent(PsiScopeProcessor.Event.SET_DECLARATION_HOLDER, this);
    }
    return result;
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
  protected @Nullable JSType getTypeFromReturnTypeElement(@NotNull PsiElement typeElement) {
    return ActionScriptPsiImplUtil.getTypeFromElement(typeElement, this);
  }

  @Override
  protected @Nullable JSType getReturnTypeFromDeclaration() {
    return null;
  }
}
