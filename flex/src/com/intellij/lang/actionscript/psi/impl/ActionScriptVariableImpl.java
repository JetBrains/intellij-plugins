package com.intellij.lang.actionscript.psi.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.actionscript.psi.ActionScriptUseScopeProvider;
import com.intellij.lang.actionscript.psi.stubs.ActionScriptVariableStub;
import com.intellij.lang.javascript.psi.JSField;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.impl.JSUseScopeProvider;
import com.intellij.lang.javascript.psi.impl.JSVariableImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.search.SearchScope;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * @author Konstantin.Ulitin
 */
public final class ActionScriptVariableImpl
  extends JSVariableImpl<ActionScriptVariableStub, JSVariable> implements JSField {

  public ActionScriptVariableImpl(ASTNode node) {
    super(node);
  }

  public ActionScriptVariableImpl(ActionScriptVariableStub stub) {
    super(stub, ActionScriptElementTypes.ACTIONSCRIPT_VARIABLE);
  }

  @Override
  public @NotNull PsiElement getNavigationElement() {
    PsiElement parent = getParent().getParent();
    if (parent instanceof JSClass) {
      PsiElement parentOriginalElement = parent.getNavigationElement();

      if (parentOriginalElement != parent) {
        JSField jsVariable = ((JSClass)parentOriginalElement).findFieldByName(getName());
        return jsVariable != null ? jsVariable : this;
      }
    }
    return JSPsiImplUtils.findTopLevelNavigatableElement(this);
  }

  @Override
  public PsiElement setName(@NotNull String name) throws IncorrectOperationException {
    String oldName = getName();
    PsiElement element = super.setName(name);
    if (getParent().getParent() instanceof JSPackageStatement) {
      ActionScriptPsiImplUtil.updateFileName(this, name, oldName);
    }
    return element;
  }

  public boolean hasQualifiedName() {
    final ActionScriptVariableStub stub = getStub();
    if (stub != null) return stub.hasQualifiedName();

    final PsiElement identifier = getNameIdentifier();
    return identifier instanceof JSReferenceExpression && ((JSReferenceExpression)identifier).getQualifier() != null;
  }

  @Override
  public @Nullable String getLiteralOrReferenceInitializerText() {
    final ActionScriptVariableStub stub = getGreenStub();
    if (stub != null && stub.isFromStubDumper()) {
      return stub.getInitializerFromStubDumper();
    }
    return super.getLiteralOrReferenceInitializerText();
  }

  @Override
  public @Nullable JSType getJSType() {
    final ActionScriptVariableStub stub = getGreenStub();
    if (stub != null && stub.isFromStubDumper()) {
      return stub.getTypeFromStubDumper(this);
    }

    return super.getJSType();
  }

  @Override
  public PsiElement getTypeElement() {
    return ActionScriptPsiImplUtil.getTypeElementFromDeclaration(this);
  }

  @Override
  public boolean processDeclarations(@NotNull PsiScopeProcessor processor,
                                     @NotNull ResolveState state,
                                     PsiElement lastParent,
                                     @NotNull PsiElement place) {
    if (skipLocal(this, processor, lastParent, place)) return true;
    return super.processDeclarations(processor, state, lastParent, place);
  }

  public static boolean skipLocal(@NotNull JSVariable variable,
                                  @NotNull PsiScopeProcessor processor,
                                  PsiElement lastParent,
                                  @NotNull PsiElement place) {
    if (lastParent != null && lastParent.getParent() == variable &&
        JSUseScopeProvider.getLexicalScopeOrFile(place) == JSUseScopeProvider.getLexicalScopeOrFile(variable)) {
      boolean skipLocal = true;

      if (ActionScriptResolveUtil.isSpecialCallResolveCaseEcmaScript(place, lastParent)) {
        skipLocal = false;
      }
      processor.handleEvent(PsiScopeProcessor.Event.SET_DECLARATION_HOLDER, variable);
      if (skipLocal) {
        return true;
      }
    }
    return false;
  }

  @Override
  public @NotNull SearchScope getUseScope() {
    return ActionScriptUseScopeProvider.findUseScope(this);
  }

  @Override
  public boolean isDeprecated() {
    return ActionScriptPsiImplUtil.isDeprecatedFromAttribute(this) || super.isDeprecated();
  }
}
