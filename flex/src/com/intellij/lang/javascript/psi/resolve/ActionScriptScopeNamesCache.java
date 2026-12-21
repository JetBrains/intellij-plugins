// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.psi.resolve;

import com.intellij.codeInsight.completion.CompletionUtilCoreImpl;
import com.intellij.extapi.psi.StubBasedPsiElementBase;
import com.intellij.javascript.flex.resolve.ActionScriptResolveProcessor;
import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.actionscript.psi.impl.ActionScriptFunctionImpl;
import com.intellij.lang.actionscript.psi.impl.ActionScriptVariableImpl;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.lang.javascript.psi.JSBlockStatement;
import com.intellij.lang.javascript.psi.JSDefinitionExpression;
import com.intellij.lang.javascript.psi.JSDestructuringContainer;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSExpressionStatement;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSLiteralExpression;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSRecursiveWalkingElementVisitor;
import com.intellij.lang.javascript.psi.JSSourceElement;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSUseNamespaceDirective;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptClassBase;
import com.intellij.lang.javascript.psi.impl.JSFileBaseImpl;
import com.intellij.lang.javascript.psi.impl.JSStubElementImpl;
import com.intellij.lang.javascript.psi.resolve.processors.JSResolveProcessor;
import com.intellij.lang.javascript.psi.util.JSStubBasedPsiTreeUtil;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.stubs.StubBuildCachedValuesManager.StubBuildCachedValueProvider;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.util.containers.ContainerUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.intellij.psi.stubs.StubBuildCachedValuesManager.getCachedValueStubBuildOptimized;

/**
 * The names of the declarations in an ActionScript scope.
 * It is the ActionScript variant of {@link JSScopeNamesCache}: it follows includes, records the used namespaces,
 * and does not go into packages and imports.
 */
public final class ActionScriptScopeNamesCache {
  private ActionScriptScopeNamesCache() {
  }

  private static final class NamesCacheVisitor extends JSRecursiveWalkingElementVisitor implements ActionScriptElementVisitor {
    private Set<JSFile> visitedIncludes;
    private final Int2ObjectMap<Object /* int -> JSElement|JSElement[] */> myRelevantDefs;
    private final JSElement myBase;

    NamesCacheVisitor(@NotNull JSElement base, @NotNull Int2ObjectMap<Object> relevantDefs) {
      myRelevantDefs = relevantDefs;
      myBase = base;
    }

    void startVisiting(@NotNull JSElement jsElement) {
      PsiElement first = null;
      PsiElement[] arrayElementsToScan = null;

      if (jsElement instanceof JSFunction function) {
        JSBlockStatement block = function.getBlock();
        if (block != null) {
          // should include comments, so start with LBRACE as an anchor; getBlock is not stub-safe, anyway
          final ASTNode node = block.getNode().getFirstChildNode();
          first = node != null ? node.getPsi() : null;
        }
      }
      else if (jsElement instanceof JSClass || jsElement instanceof JSPackageStatement) {
        arrayElementsToScan = getSourceElements(jsElement);
      }
      else if (jsElement instanceof JSVariable) {
        arrayElementsToScan = PsiElement.EMPTY_ARRAY;
      }
      else if (jsElement instanceof JSObjectLiteralExpression objectLiteral) {
        arrayElementsToScan = objectLiteral.getProperties();
      }
      else if (jsElement instanceof JSFile) {
        arrayElementsToScan = getSourceElements(jsElement);
      }
      else if (jsElement instanceof JSVarStatement varStatement) {
        arrayElementsToScan = varStatement.getStubSafeVariables();
      }
      else {
        first = jsElement.getFirstChild();
      }

      if (arrayElementsToScan != null) {
        for (PsiElement elt : arrayElementsToScan) {
          elt.accept(this);
        }
      }
      else {
        for (PsiElement e = first; e != null; e = e.getNextSibling()) {
          if (e instanceof JSSourceElement || e instanceof JSVariable || e instanceof JSProperty ||
              e instanceof JSDestructuringContainer || e instanceof PsiComment) {
            e.accept(this);
          }
        }
      }
    }

    @Override
    public void visitJSDefinitionExpression(final @NotNull JSDefinitionExpression node) {
    }

    @Override
    public void visitJSExpressionStatement(@NotNull JSExpressionStatement node) {
      final JSExpression expression = node.getExpression();

      if (expression instanceof JSLiteralExpression) {
        String rawText = expression.getText();
        // optimization
        if (rawText.contains(JSResolveUtil.USE_STRICT)) {
          String text = InjectedLanguageManager.getInstance(node.getProject()).getUnescapedText(expression);
          if (JSResolveUtil.SINGLE_QUOTED_USE_STRICT.equals(text) ||
              JSResolveUtil.QUOTED_USE_STRICT.equals(text)) {
            addRelevantDef(new ImplicitJSVariableImpl(JSResolveUtil.USE_STRICT, (JSType)null, node));
          }
        }
      }
      // avoid expanding doc comments attached to expr statements
      if (expression != null) visitJSExpression(expression);
    }

    @Override
    public void visitJSVariable(final @NotNull JSVariable node) {
      if (node.hasBlockScope()) return;
      // var com.foo.myVar;
      // FlexCompletionTest.testAs2Completion6
      if (node instanceof ActionScriptVariableImpl variable && variable.hasQualifiedName()) return;
      processUseDirectiveInAttrList(node);
      addRelevantDef(node);
    }

    private void processUseDirectiveInAttrList(@NotNull JSAttributeListOwner node) {
      JSAttributeList attributeList = node.getAttributeList();
      if (attributeList == null) return;

      PsiElement elt;
      StubElement<?> stub = attributeList instanceof StubBasedPsiElementBase<?> stubBased ? stubBased.getStub() : null;
      if (stub != null) {
        StubElement<? extends PsiElement> useNamespaceDirectiveInStub =
          stub.findChildStubByElementType(ActionScriptElementTypes.USE_NAMESPACE_DIRECTIVE);
        elt = useNamespaceDirectiveInStub != null ? useNamespaceDirectiveInStub.getPsi() : null;
      }
      else {
        ASTNode useNs = attributeList.getNode().findChildByType(ActionScriptElementTypes.USE_NAMESPACE_DIRECTIVE);
        elt = useNs != null ? useNs.getPsi() : null;
      }
      if (elt != null) {
        elt.accept(this);
      }
    }

    @Override
    public void visitJSIncludeDirective(final @NotNull JSIncludeDirective includeDirective) {
      final PsiFile psiFile = includeDirective.resolveFile();

      if (!(psiFile instanceof JSFile file) || myBase.getContainingFile() == psiFile) return;
      if (visitedIncludes != null && visitedIncludes.contains(file)) return;
      if (visitedIncludes == null) {
        visitedIncludes = new HashSet<>();
      }
      visitedIncludes.add(file);

      file.putUserData(JSResolveUtil.contextKey, myBase);
      startVisiting(file);
    }

    @Override
    public void visitJSVarStatement(final @NotNull JSVarStatement node) {
      for (JSVariable var : node.getStubSafeVariables()) {
        var.accept(this);
      }
    }

    @Override
    public void visitJSParameter(@NotNull JSParameter node) { }

    @Override
    public void visitJSFunctionExpression(final @NotNull JSFunctionExpression node) {
      // do not go inside other funcs
    }

    @Override
    public void visitJSProperty(@NotNull JSProperty node) {
      addRelevantDef(node);
    }

    @Override
    public void visitJSObjectLiteralExpression(final @NotNull JSObjectLiteralExpression node) {
      // do not go inside other funcs
    }

    @Override
    public void visitJSClass(final @NotNull JSClass aClass) {
      processUseDirectiveInAttrList(aClass);
      addRelevantDef(aClass);
      // do not go inside other funcs
    }

    @Override
    public void visitJSPackageStatement(@NotNull JSPackageStatement packageStatement) {
      // do not go inside other funcs
    }

    @Override
    public void visitJSFunctionDeclaration(final @NotNull JSFunction node) {
      if (node instanceof ActionScriptFunctionImpl function && function.hasQualifiedName()) return;
      processUseDirectiveInAttrList(node);
      addRelevantDef(node);
    }

    @Override
    public void visitJSNamespaceDeclaration(@NotNull JSNamespaceDeclaration namespaceDeclaration) {
      addRelevantDef(namespaceDeclaration);
    }

    @Override
    public void visitJSImportStatement(final @NotNull JSImportStatement importStatement) {
      // do not expand tree
    }

    @Override
    public void visitJSUseNamespaceDirective(final @NotNull JSUseNamespaceDirective useNamespaceDirective) {
      final String namespaceToBeUsed = useNamespaceDirective.getNamespaceToBeUsed();
      if (namespaceToBeUsed != null) addNamedElement(useNamespaceDirective, namespaceToBeUsed.hashCode());
    }

    private void addRelevantDef(final @NotNull JSElement node) {
      final String name = node.getName();
      if (name != null) {
        addNamedElement(node, name.hashCode());
      }
    }

    private void addNamedElement(final @NotNull JSElement node, final int key) {
      JSScopeNamesCache.addElementCompact(myRelevantDefs, node, key);
    }
  }

  private static PsiElement @NotNull [] getSourceElements(@NotNull PsiElement owner) {
    if (owner instanceof JSStubElementImpl<?> stubElement) {
      return stubElement.getStubOrPsiChildren(ActionScriptTokenSets.SOURCE_ELEMENTS, JSSourceElement.ARRAY_FACTORY);
    }
    if (owner instanceof JSFile jsFile) return jsFile.getStatements();
    return JSSourceElement.EMPTY_ARRAY;
  }

  private static final StubBuildCachedValueProvider<Int2ObjectMap<Object>, JSElement> CACHED_DEFS_PROVIDER =
    new StubBuildCachedValueProvider<>("AS.CachedDefs", it -> {
      Int2ObjectMap<Object> relevantDefs = new Int2ObjectOpenHashMap<>();
      new NamesCacheVisitor(it, relevantDefs).startVisiting(it);
      return new CachedValueProvider.Result<>(relevantDefs, it);
    });

  private static @NotNull Int2ObjectMap<Object> getOrCreateNamesForScope(@NotNull JSElement scope) {
    if (scope instanceof JSFileBaseImpl file && file.getStub() != null) {
      return CachedValuesManager.getCachedValue(scope, JSScopeNamesCache.STUBBED_CACHED_DEFS_KEY, () -> {
        Int2ObjectMap<Object> relevantDefs = JSStubBasedPsiTreeUtil.buildStubBasedNamesMap(scope);
        return new CachedValueProvider.Result<>(relevantDefs, scope);
      });
    }
    return getCachedValueStubBuildOptimized(scope, CACHED_DEFS_PROVIDER);
  }

  public static @NotNull List<JSElement> getNamedElementsInScope(@NotNull JSElement scope, @Nullable String name) {
    Int2ObjectMap<Object> defsMap = getOrCreateNamesForScope(scope);
    if (name != null) {
      final Object defs = defsMap.get(name.hashCode());
      if (defs instanceof JSElement element) return Collections.singletonList(element);
      if (defs instanceof JSElement[] elements) return Arrays.asList(elements);
      return Collections.emptyList();
    }
    return ContainerUtil.concat(ContainerUtil.map(defsMap.values(), e -> {
      return e instanceof JSElement element ? Collections.singletonList(element) : Arrays.asList((JSElement[])e);
    }));
  }

  /**
   * The ActionScript variant of {@link JSResolveUtil#processDeclarationsInScope}.
   */
  public static boolean processDeclarationsInScope(@NotNull JSElement scope,
                                                   @NotNull PsiScopeProcessor processor,
                                                   @NotNull ResolveState state,
                                                   @Nullable PsiElement lastParent,
                                                   @NotNull PsiElement place) {
    JSElement originalScope = CompletionUtilCoreImpl.getOriginalElement(scope);
    if (originalScope == null) return true;
    String requiredName = processor instanceof JSResolveProcessor resolveProcessor ? resolveProcessor.getName() : null;

    boolean result = true;
    for (JSElement element : getNamedElementsInScope(originalScope, requiredName)) {
      result &= element.processDeclarations(processor, state, null, place);
    }

    if (result &&
        originalScope instanceof ActionScriptClassBase<?> clazz &&
        processor instanceof JSResolveProcessorEx processorEx &&
        processorEx.isToProcessHierarchy() &&
        !(processor instanceof ActionScriptResolveProcessor asProcessor && !asProcessor.isToProcessActionScriptImplicits())) {
      processor.handleEvent(ResolveProcessor.INHERITED_CLASSES_STARTED, clazz);
      for (JSClass implicitInterface : clazz.getImplicitlyDeclaredInterfaces()) {
        result = implicitInterface.processDeclarations(processor, state, lastParent, place);
      }
      processor.handleEvent(ResolveProcessor.INHERITED_CLASSES_FINISHED, clazz);
    }
    return result;
  }
}
