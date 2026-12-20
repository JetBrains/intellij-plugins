package com.intellij.lang.actionscript.psi.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.actionscript.psi.stubs.ActionScriptParameterStub;
import com.intellij.lang.javascript.psi.JSParameterTypeDecorator;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.impl.JSParameterImpl;
import com.intellij.lang.javascript.psi.types.JSParameterTypeDecoratorImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ActionScriptParameterImpl extends JSParameterImpl {

  public ActionScriptParameterImpl(ASTNode node) {
    super(node);
  }

  public ActionScriptParameterImpl(ActionScriptParameterStub stub) {
    super(stub, ActionScriptElementTypes.ACTIONSCRIPT_PARAMETER);
  }

  @Override
  public boolean isOptional() {
    ActionScriptParameterStub stub = (ActionScriptParameterStub)getGreenStub();
    if (stub != null && stub.isFromStubDumper()) return stub.isOptionalFromStubDumper();

    return super.isOptional();
  }

  @Override
  public boolean isDecoratorRest() {
    ActionScriptParameterStub stub = (ActionScriptParameterStub)getGreenStub();
    if (stub != null && stub.isFromStubDumper()) return stub.isTypeRestFromStubDumper();

    return super.isDecoratorRest();
  }

  @Override
  public @NotNull JSParameterTypeDecorator getTypeDecorator() {
    ActionScriptParameterStub stub = (ActionScriptParameterStub)getGreenStub();
    if (stub != null && stub.isFromStubDumper()) {
      return new JSParameterTypeDecoratorImpl(getJSType(), isOptional(), isRest(), isDecoratorRest());
    }

    return super.getTypeDecorator();
  }

  @Override
  public @Nullable JSType getJSType() {
    ActionScriptParameterStub stub = (ActionScriptParameterStub)getGreenStub();
    if (stub != null && stub.isFromStubDumper()) {
      return stub.getTypeFromStubDumper(this);
    }

    return super.getJSType();
  }

  @Override
  public @Nullable String getLiteralOrReferenceInitializerText() {
    ActionScriptParameterStub stub = (ActionScriptParameterStub)getGreenStub();
    if (stub != null && stub.isFromStubDumper()) {
      return stub.getInitializerFromStubDumper();
    }
    return super.getLiteralOrReferenceInitializerText();
  }

  @Override
  public boolean calculateIsOptional() {
    return getInitializer() != null;
  }

  @Override
  public PsiElement getTypeElement() {
    return ActionScriptPsiImplUtil.getTypeElementFromDeclaration(this);
  }

  @Override
  public boolean isDeprecated() {
    return ActionScriptPsiImplUtil.isDeprecatedFromAttribute(this) || super.isDeprecated();
  }
}
