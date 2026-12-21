package com.intellij.lang.actionscript.psi.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.actionscript.psi.stubs.ActionScriptParameterStub;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSParameterTypeDecorator;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.impl.JSParameterImpl;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.types.JSParameterTypeDecoratorImpl;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ActionScriptParameterImpl extends JSParameterImpl {

  /**
   * Returns ActionScript for the elements of decompiled SWF files too. The language of such a file is not a JavaScript dialect.
   */
  @Override
  public @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  public ActionScriptParameterImpl(ASTNode node) {
    super(node);
  }

  public ActionScriptParameterImpl(ActionScriptParameterStub stub) {
    super(stub, ActionScriptElementTypes.ACTIONSCRIPT_PARAMETER);
  }

  @Override
  public @Nullable JSAttributeList getAttributeList() {
    return ActionScriptTokenSets.getAttributeList(this);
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
  public @Nullable JSType doGetExplicitlyDeclaredType() {
    JSType type = JSPsiImplUtils.getTypeFromElement(getTypeElement(), this);
    return type != null ? type : super.doGetExplicitlyDeclaredType();
  }

  @Override
  public boolean isDeprecated() {
    return ActionScriptPsiImplUtil.isDeprecatedFromAttribute(this) || super.isDeprecated();
  }
}
