package com.intellij.lang.actionscript.psi.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.actionscript.psi.ActionScriptUseScopeProvider;
import com.intellij.lang.actionscript.psi.stubs.ActionScriptFunctionStub;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.documentation.JSDocumentationUtils;
import com.intellij.lang.javascript.index.JSSymbolUtil;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSNamespace;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.impl.JSFunctionCachedDataBuilder;
import com.intellij.lang.javascript.psi.impl.JSFunctionImpl;
import com.intellij.lang.javascript.psi.impl.JSFunctionNodesVisitor;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.types.JSNamedTypeFactory;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.search.SearchScope;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * @author Konstantin.Ulitin
 */
public final class ActionScriptFunctionImpl extends JSFunctionImpl<ActionScriptFunctionStub> {
  public ActionScriptFunctionImpl(ASTNode node) {
    super(node);
  }

  public ActionScriptFunctionImpl(ActionScriptFunctionStub stub) {
    super(stub, ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION);
  }

  @Override
  public @NotNull SearchScope getUseScope() {
    if (isConstructor()) return super.getUseScope();
    return ActionScriptUseScopeProvider.findUseScope(this);
  }

  public boolean hasQualifiedName() {
    final ActionScriptFunctionStub stub = getStub();
    if (stub != null) return stub.hasQualifiedName();

    return getNamespaceFromReferenceName(this) != null;
  }

  public static @Nullable JSQualifiedName getNamespaceFromReferenceName(@NotNull JSNamedElement functionOrClass) {
    JSReferenceExpression namespaceReference = getNamespaceReference(functionOrClass);
    return namespaceReference != null ? JSSymbolUtil.getAccurateReferenceName(namespaceReference) : null;
  }

  public static @Nullable JSReferenceExpression getNamespaceReference(@NotNull JSNamedElement functionOrClass) {
    final PsiElement identifier = functionOrClass.getNameIdentifier();
    if (identifier == null) return null;
    PsiElement dot = PsiTreeUtil.skipWhitespacesAndCommentsBackward(identifier);
    if (dot == null || dot.getNode().getElementType() != JSTokenTypes.DOT) return null;
    PsiElement qualifier = PsiTreeUtil.skipWhitespacesAndCommentsBackward(dot);
    return qualifier instanceof JSReferenceExpression ? (JSReferenceExpression)qualifier : null;
  }

  public @Nullable JSQualifiedName calculateNamespace() {
    final PsiElement parent = ActionScriptResolveUtil.findParent(this);
    if ((parent instanceof JSFile || parent instanceof JSPackageStatement)) {
      JSQualifiedName nsFromName = getNamespaceFromReferenceName(this);
      return nsFromName != null ? nsFromName : JSPsiImplUtils.getNamespace(this);
    }

    return null;
  }

  @Override
  public @NotNull JSNamespace calculateSymbolNamespace() {
    JSQualifiedName ns = calculateNamespace();
    return JSNamedTypeFactory.createNamespace(ns, JSSymbolUtil.getContext(this, useTypesFromJSDoc()), this, true, true, false);
  }

  @Override
  public boolean calculateNamespaceExplicitlyDeclared() {
    return true;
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
  protected boolean canHaveAccessorKeywordAfterFunctionName() {
    return true;
  }

  @Override
  protected @NotNull JSFunctionNodesVisitor createCachingVisitor(JSFunctionCachedDataBuilder cachedData,
                                                                 List<JSFunction> nestedFuns) {
    return new JSFunctionNodesVisitor(this, cachedData, nestedFuns) {

      @Override
      protected @Nullable JSType addReturnTypeFromEvaluated(List<JSType> types, boolean canBeVoid) {
        return null;
      }
    };
  }

  @Override
  public PsiElement getReturnTypeElement() {
    return ActionScriptPsiImplUtil.getTypeElementFromDeclaration(this);
  }

  @Override
  public boolean hasExplicitlyDeclaredReturnType() {
    ActionScriptFunctionStub stub = getGreenStub();
    if (stub != null && stub.isFromStubDumper()) {
      return false;
    }
    return super.hasExplicitlyDeclaredReturnType();
  }

  @Override
  public @Nullable JSType getReturnType() {
    ActionScriptFunctionStub stub = getGreenStub();
    if (stub != null && stub.isFromStubDumper()) {
      return stub.getStubDumperReturnType(this);
    }
    return super.getReturnType();
  }

  @Override
  public boolean isOverride() {
    ActionScriptFunctionStub stub = getGreenStub();
    if (stub != null && stub.isFromStubDumper()) {
      return false;
    }
    return super.isOverride();
  }

  @Override
  public boolean isReferencesArguments() {
    ActionScriptFunctionStub stub = getGreenStub();
    if (stub != null && stub.isFromStubDumper()) return false;

    return super.isReferencesArguments();
  }

  @Override
  public boolean isDeprecated() {
    ActionScriptFunctionStub stub = getGreenStub();
    if (stub != null) return stub.isDeprecated();

    if (ActionScriptPsiImplUtil.isDeprecatedFromAttribute(this)) return true;
    return JSDocumentationUtils.calculateDeprecated(this);
  }

  @Override
  protected @Nullable JSType getReturnTypeFromDeclaration() {
    return null;
  }
}
