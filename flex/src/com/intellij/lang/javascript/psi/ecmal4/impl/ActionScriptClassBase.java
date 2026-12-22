package com.intellij.lang.javascript.psi.ecmal4.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSField;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSNamespace;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceList;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ActionScriptScopeNamesCache;
import com.intellij.lang.javascript.psi.resolve.JSImportHandler;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveProcessorEx;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.stubs.JSQualifiedStub;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.tree.TokenSet;
import com.intellij.psi.util.CachedValue;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.util.PsiModificationTracker;
import com.intellij.util.ArrayFactory;
import com.intellij.util.SmartList;
import com.intellij.util.ThreeState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;


public abstract class ActionScriptClassBase<StubT extends JSQualifiedStub<?>> extends JSClassBase<StubT> {

  private volatile @NotNull ThreeState myHasBindableMembers = ThreeState.UNSURE;

  protected ActionScriptClassBase(ASTNode node) {
    super(node);
  }

  public ActionScriptClassBase(StubT stub, IElementType aClass) {
    super(stub, aClass);
  }

  @Override
  protected boolean processMembers(PsiScopeProcessor processor, ResolveState substitutor, PsiElement lastParent, PsiElement place) {
    return ActionScriptScopeNamesCache.processDeclarationsInScope(this, processor, substitutor, lastParent, place);
  }

  @Override
  public JSAttributeList getAttributeList() {
    return ActionScriptTokenSets.getAttributeList(this);
  }

  @Override
  public @Nullable JSQualifiedName getNamespace() {
    final StubT stub = getGreenStub();
    if (stub != null) return stub.getNamespace();

    return ActionScriptPsiImplUtil.getNamespace(this);
  }

  @Override
  public @NotNull JSNamespace calculateSymbolNamespace() {
    return ActionScriptPsiImplUtil.calculateSymbolNamespace(this);
  }

  @Override
  public boolean calculateNamespaceExplicitlyDeclared() {
    return ActionScriptPsiImplUtil.calculateNamespaceExplicitlyDeclared(this);
  }

  private static final Key<CachedValue<JSInheritanceUtil.CacheByEnforcedResolveScope<JSClass[]>>> SUPER_CLASSES_KEY =
    Key.create("actionscript.class.super.classes");
  private static final Key<CachedValue<JSInheritanceUtil.CacheByEnforcedResolveScope<JSClass[]>>> IMPLEMENTED_INTERFACES_KEY =
    Key.create("actionscript.class.implemented.interfaces");

  @Override
  public JSClass @NotNull [] getSuperClasses() {
    return getClassesFromReferenceList(true);
  }

  @Override
  public JSClass @NotNull [] getImplementedInterfaces() {
    return getClassesFromReferenceList(false);
  }

  private JSClass[] getClassesFromReferenceList(boolean extendsList) {
    CachedValueProvider<JSInheritanceUtil.CacheByEnforcedResolveScope<JSClass[]>> provider = () ->
      CachedValueProvider.Result.create(new JSInheritanceUtil.CacheByEnforcedResolveScope<>() {
        @Override
        protected JSClass[] computeForScope(final @Nullable GlobalSearchScope scope) {
          return (extendsList ? computeExtendsClasses() : computeImplementsClasses()).toArray(JSClass.EMPTY_ARRAY);
        }
      }, PsiModificationTracker.MODIFICATION_COUNT);
    return CachedValuesManager.getCachedValue(this, extendsList ? SUPER_CLASSES_KEY : IMPLEMENTED_INTERFACES_KEY, provider)
      .compute().clone();
  }

  private @NotNull List<JSClass> computeExtendsClasses() {
    JSReferenceList extendsList = getExtendsList();
    if (extendsList == null) {
      if (!JSCommonTypeNames.OBJECT_CLASS_NAME.equals(getQualifiedName())) {
        PsiElement element = ActionScriptResolveUtil.findClassFromNamespace(JSCommonTypeNames.OBJECT_CLASS_NAME, this);
        if (element instanceof JSClass) return Collections.singletonList((JSClass)element);
      }
      return Collections.emptyList();
    }
    return resolveReferenceList(extendsList);
  }

  private @NotNull List<JSClass> computeImplementsClasses() {
    List<JSClass> classes = new ArrayList<>();
    JSReferenceList implementsList = getImplementsList();
    if (implementsList != null) {
      classes.addAll(resolveReferenceList(implementsList));
    }

    if (isImplicitlyDeclaringEventDispatcher(this)) {
      PsiElement element = ActionScriptResolveUtil.findClassFromNamespace(ActionScriptResolveUtil.FLASH_EVENTS_IEVENT_DISPATCHER, this);
      if (element instanceof JSClass && !classes.contains(element)) {
        classes.add((JSClass)element);
      }
    }
    return classes;
  }

  private static @NotNull List<JSClass> resolveReferenceList(@NotNull JSReferenceList referenceList) {
    JSImportHandler importHandler = JSDialectSpecificHandlersFactory.forElement(referenceList).getImportHandler();
    List<JSClass> result = new ArrayList<>();
    for (String text : referenceList.getReferenceTexts()) {
      if (StringUtil.isEmpty(text)) continue;
      String qName = importHandler.resolveTypeName(text, referenceList).getQualifiedName();
      PsiElement clazz = ActionScriptResolveUtil.findClassFromNamespace(qName, referenceList);
      if (clazz instanceof JSClass) result.add((JSClass)clazz);
    }
    return result;
  }

  @Override
  public <Psi extends PsiElement> Psi @NotNull [] getStubOrPsiChildren(@NotNull TokenSet filter, Psi @NotNull [] array) {
    return super.getStubOrPsiChildren(ActionScriptTokenSets.withActionScriptTypes(filter), array);
  }

  @Override
  public <Psi extends PsiElement> Psi @NotNull [] getStubOrPsiChildren(@NotNull TokenSet filter, @NotNull ArrayFactory<? extends Psi> f) {
    return super.getStubOrPsiChildren(ActionScriptTokenSets.withActionScriptTypes(filter), f);
  }

  static boolean isImplicitlyDeclaringEventDispatcher(JSClass clazz) {
    if (!(clazz instanceof ActionScriptClassBase c)) {
      return false;
    }

    if (ActionScriptResolveUtil.isImplicitlyDeclaringEventDispatcher(clazz.getAttributeList())) {
      return true;
    }

    // we don't need synchronized block here, since the only place that can wedge in with negative consequences is clearCaches()
    // but it is executed in write action while this code requires read action

    if (c.myHasBindableMembers == ThreeState.UNSURE) {
      c.initFields();
    }
    if (c.myHasBindableMembers == ThreeState.UNSURE) {
      c.initFunctions();
    }
    if (c.myHasBindableMembers == ThreeState.UNSURE) {
      c.myHasBindableMembers = ThreeState.NO;
    }

    return c.myHasBindableMembers == ThreeState.YES;
  }

  @Override
  protected <E extends PsiElement> E @NotNull [] getStubChildrenByType(StubElement<?> stub, ArrayFactory<? extends E> f, TokenSet set) {
    set = ActionScriptTokenSets.withActionScriptTypes(set);
    assert !set.contains(ActionScriptElementTypes.INCLUDE_DIRECTIVE);

    ArrayList<E> result = new ArrayList<>(Arrays.asList(stub.getChildrenByType(set, f)));
    JSIncludeDirective[] includes = stub.getChildrenByType(ActionScriptElementTypes.INCLUDE_DIRECTIVE, JSIncludeDirective[]::new);
    Collection<JSFile> visited = new HashSet<>();
    TokenSet filter = TokenSet.orSet(set, TokenSet.create(ActionScriptElementTypes.INCLUDE_DIRECTIVE));
    for (JSIncludeDirective include : includes) {
      PsiFile file = include.resolveFile();
      if (file instanceof JSFile) {
        ActionScriptResolveUtil.processIncludedFiles(filter, (JSFile)file, result, visited);
      }
    }
    return result.toArray(f.create(result.size()));
  }

  @Override
  protected void updateStateForField(@NotNull JSField field) {
    if (myHasBindableMembers == ThreeState.UNSURE) {
      if (ActionScriptResolveUtil.isImplicitlyDeclaringEventDispatcher(field.getAttributeList())) {
        myHasBindableMembers = ThreeState.YES;
      }
    }
  }

  @Override
  protected void updateStateForFunction(@NotNull JSFunction function) {
    if (myHasBindableMembers == ThreeState.UNSURE) {
      if (JSPsiImplUtils.isGetterOrSetter(function)) {
        final JSAttributeList attributeList = function.getAttributeList();
        if (attributeList != null && !attributeList.hasModifier(JSAttributeList.ModifierType.STATIC)) {
          if (ActionScriptResolveUtil.isImplicitlyDeclaringEventDispatcher(attributeList)) {
            myHasBindableMembers = ThreeState.YES;
          }
        }
      }
    }
  }


  private boolean isImplicitlyDeclared(JSClass clazz) {
    return isImplicitlyDeclaringEventDispatcher(this) &&
           ActionScriptResolveUtil.FLASH_EVENTS_IEVENT_DISPATCHER.equals(clazz.getQualifiedName());
  }

  public @NotNull Collection<JSClass> getImplicitlyDeclaredInterfaces() {
    List<JSClass> classes = null;

    for (JSClass clazz : getImplementedInterfaces()) {
      if (isImplicitlyDeclared(clazz)) {
        if (classes == null) classes = new SmartList<>();
        classes.add(clazz);
      }
    }

    return classes != null ? classes : Collections.emptyList();
  }

  @Override
  public JSFunction getConstructor() {
    return findFunctionByName(getName());
  }

  @Override
  protected boolean needProcessClass(@Nullable JSResolveProcessorEx resolveProcessor, @Nullable PsiElement place) {
    return super.needProcessClass(resolveProcessor, place) && !needResolveReferenceInOtherFile(resolveProcessor, place);
  }

  protected boolean needResolveReferenceInOtherFile(JSResolveProcessorEx resolveProcessor,
                                                    @Nullable PsiElement place) {
    return ActionScriptDialectDetector.isActionScript(getContainingFile()) &&
           resolveProcessor != null &&
           resolveProcessor.isTypeContext() &&
           resolveProcessor.getName() != null &&
           (place instanceof JSReferenceExpression) &&
           place.getContainingFile().getOriginalFile() != getContainingFile().getOriginalFile();
  }

  @Override
  protected JSClass[] getSuperClassesForProcess(@NotNull PsiElement place) {
    return JSInheritanceUtil.withEnforcedScope(this::getSuperClasses, JSResolveUtil.getResolveScope(place));
  }

  @Override
  protected String getMethodName(@NotNull JSFunction function) {
    return ActionScriptResolveUtil.replaceInternalName(function.getName());
  }

  @Override
  protected void clearCachesSync() {
    super.clearCachesSync();
    myHasBindableMembers = ThreeState.UNSURE;
  }

  @Override
  public String getName() {
    final JSQualifiedStub<?> classStub = getGreenStub();
    if (classStub != null) return classStub.getName();

    final PsiElement nameIdentifier = getNameIdentifier();
    if (nameIdentifier != null) {
      String name = JSPsiImplUtils.getNameFromIdentifier(nameIdentifier.getNode());
      return ActionScriptResolveUtil.replaceInternalName(name);
    }
    return null;
  }
}
