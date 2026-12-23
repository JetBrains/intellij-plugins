package com.intellij.lang.actionscript.psi.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.actionscript.psi.ActionScriptUseScopeProvider;
import com.intellij.lang.actionscript.psi.stubs.ActionScriptFunctionStub;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.documentation.JSDocumentationUtils;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.index.JSSymbolUtil;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSNamespace;
import com.intellij.lang.javascript.psi.JSParameterList;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.impl.JSFunctionCachedDataBuilder;
import com.intellij.lang.javascript.psi.impl.JSFunctionImpl;
import com.intellij.lang.javascript.psi.impl.JSFunctionNodesVisitor;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ActionScriptScopeNamesCache;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ResolveProcessor;
import com.intellij.lang.javascript.psi.types.JSAnyType;
import com.intellij.lang.javascript.psi.types.JSNamedTypeFactory;
import com.intellij.openapi.util.Comparing;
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

  /**
   * Returns ActionScript for the elements of decompiled SWF files too. The language of such a file is not a JavaScript dialect.
   */
  @Override
  public @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  public ActionScriptFunctionImpl(ASTNode node) {
    super(node);
  }

  public ActionScriptFunctionImpl(ActionScriptFunctionStub stub) {
    super(stub, ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION);
  }

  /**
   * Also detects the constructor of the {@code Vector$object} class. The name of this class is {@code Vector}.
   */
  @Override
  public boolean isConstructor() {
    ActionScriptFunctionStub stub = getGreenStub();
    if (stub != null) return stub.isConstructor();
    PsiElement parent = JSResolveUtil.findParent(this);
    if (parent instanceof JSClass jsClass) {
      return Comparing.equal(jsClass.getName(), ActionScriptResolveUtil.replaceInternalName(getName()), true);
    }
    return super.isConstructor();
  }

  /**
   * Returns the MXML class for a method of an MXML script, so the shared JavaScript code finds the class of the method.
   */
  @Override
  public PsiElement getContext() {
    PsiElement context = super.getContext();
    JSClass xmlBackedClass = context instanceof JSFile file ? ActionScriptResolveUtil.getXmlBackedClass(file) : null;
    return xmlBackedClass != null ? xmlBackedClass : context;
  }

  @Override
  public @Nullable JSAttributeList getAttributeList() {
    return ActionScriptTokenSets.getAttributeList(this);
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
      return nsFromName != null ? nsFromName : ActionScriptPsiImplUtil.getNamespace(this);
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
  protected @Nullable JSType getTypeFromReturnTypeElement(@NotNull PsiElement typeElement) {
    return ActionScriptPsiImplUtil.getTypeFromElement(typeElement, this);
  }

  @Override
  protected @Nullable JSType getReturnTypeFromDeclaration() {
    ActionScriptFunctionStub stub = getGreenStub();
    return stub != null ? stub.getDeclaredReturnType(this) : null;
  }

  @Override
  public @NotNull PsiElement getNavigationElement() {
    PsiElement parent = getParent();
    if (parent instanceof JSClass parentClass) {
      PsiElement parentOriginalElement = ActionScriptPsiImplUtil.findTopLevelNavigatableElement(parentClass);

      if (parentOriginalElement != parent) {
        JSFunction functionByNameAndKind = parentOriginalElement instanceof JSClass originalClass
                                           ? originalClass.findFunctionByNameAndKind(getName(), getKind())
                                           : null;
        return functionByNameAndKind != null ? functionByNameAndKind : isDecompiledConstructor() ? parentOriginalElement : this;
      }
    }
    return ActionScriptPsiImplUtil.findTopLevelNavigatableElement(this);
  }

  private boolean isDecompiledConstructor() {
    if (!isConstructor()) return false;
    JSAttributeList attributeList = getAttributeList();
    if (attributeList == null || !attributeList.hasModifier(JSAttributeList.ModifierType.NATIVE)) return false;
    JSParameterList parameterList = getParameterList();
    if (parameterList == null || parameterList.getParameters().length != 0) return false;
    return getReturnType() instanceof JSAnyType;
  }
}
