// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.completion;

import com.intellij.codeInsight.completion.CompletionUtil;
import com.intellij.codeInsight.completion.PrefixMatcher;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.codeInsight.lookup.LookupElementDecorator;
import com.intellij.codeInsight.lookup.LookupElementPresentation;
import com.intellij.codeInsight.lookup.LookupElementRenderer;
import com.intellij.lang.javascript.completion.JSCompletionContributor;
import com.intellij.lang.javascript.completion.JSCompletionUtil;
import com.intellij.lang.javascript.completion.JSLookupContext;
import com.intellij.lang.javascript.completion.JSLookupElementInfo;
import com.intellij.lang.javascript.completion.JSLookupElementInfoImpl;
import com.intellij.lang.javascript.completion.JSLookupElementMerger;
import com.intellij.lang.javascript.completion.JSLookupPriority;
import com.intellij.lang.javascript.completion.JSLookupUtilImpl;
import com.intellij.lang.javascript.completion.JSSmartCompletionVariantsHandler;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.formatter.JSCodeStyleSettings;
import com.intellij.lang.javascript.index.JSItemPresentation;
import com.intellij.lang.javascript.index.JSSymbolUtil;
import com.intellij.lang.javascript.psi.JSArgumentList;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSParameterItem;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSTypeUtils;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackage;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceListMember;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptClassBase;
import com.intellij.lang.javascript.psi.impl.JSFunctionImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.BaseJSSymbolProcessor;
import com.intellij.lang.javascript.psi.resolve.CompletionResultSink;
import com.intellij.lang.javascript.psi.resolve.ImplicitJSVariableImpl;
import com.intellij.lang.javascript.psi.resolve.JSCompletionPlaceFilter;
import com.intellij.lang.javascript.psi.resolve.JSDefaultPlaceFilters;
import com.intellij.lang.javascript.psi.resolve.ResolveProcessor;
import com.intellij.lang.javascript.psi.types.JSTypeSubstitutor;
import com.intellij.lang.javascript.psi.types.primitives.JSPrimitiveFunctionType;
import com.intellij.lang.javascript.refactoring.JSNamesValidation;
import com.intellij.openapi.util.Condition;
import com.intellij.psi.PsiCodeFragment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import com.intellij.util.ProcessingContext;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The completion result sink for ActionScript references.
 * It gives the members of each base class a lower priority than the members of its subclass.
 */
public final class ActionScriptCompletionResultSink extends CompletionResultSink {
  private @Nullable JSType mySmartCompletionExpectedType;
  private boolean mySmartCompletionExpectedTypeComputed;
  private ProcessingContext mySmartCompletionInheritanceProcessingContext;
  private final @Nullable PrefixMatcher myMatcher;
  private boolean myOnlyClasses;

  public ActionScriptCompletionResultSink(@Nullable PsiElement place,
                                          @Nullable PrefixMatcher matcher,
                                          @NotNull Set<String> ignoredNames,
                                          boolean firstOverloadOnly,
                                          boolean global) {
    super(place, matcher, ignoredNames, firstOverloadOnly, global);
    myMatcher = matcher;
  }

  /**
   * Accepts each variant at a reference expression, except at a constructor name, in a reference list and in a strict type context.
   */
  @Override
  protected @NotNull JSCompletionPlaceFilter createPlaceFilter(@NotNull PsiElement place) {
    if (place instanceof JSReferenceExpression &&
        !ResolveProcessor.completeConstructorName(place) &&
        !(place.getParent() instanceof JSReferenceListMember)) {
      return JSDefaultPlaceFilters.ANY;
    }
    return super.createPlaceFilter(place);
  }

  /**
   * Keeps a name that is a valid ActionScript type name, such as {@code *}, and quotes each other name.
   */
  @Override
  protected @Nullable String getPresentableName(@NotNull PsiElement namedElement) {
    String name = ResolveProcessor.getName(namedElement);
    if (name == null || JSNamesValidation.isUnqualifiedType(name)) return name;
    // an implicit variable of an ordinary string literal, for example 'use strict'
    if (namedElement instanceof ImplicitJSVariableImpl) return null;
    return JSSymbolUtil.quoteIfSpecialPropertyName(name, false, JSCodeStyleSettings.getQuoteChar(place != null ? place : namedElement));
  }

  @Override
  public void acceptOnlyClasses(@NotNull Condition<? super JSClass> classFilter) {
    super.acceptOnlyClasses(classFilter);
    myOnlyClasses = true;
  }

  @Override
  public boolean accepts(PsiElement element) {
    if (element instanceof JSPackage jsPackage) {
      String name = jsPackage.getName();
      if (name == null || isEditedPackage(jsPackage)) return false;
      // the class filter rejects a package, but a package can contain an acceptable class
      if (myOnlyClasses) return myMatcher == null || myMatcher.prefixMatches(name);
    }
    return super.accepts(element);
  }

  /**
   * Checks for the package that has the incomplete name from the package statement at the caret.
   */
  private boolean isEditedPackage(@NotNull JSPackage jsPackage) {
    return place != null &&
           place.getParent() instanceof JSPackageStatement statement &&
           CompletionUtil.getOriginalElement(statement) instanceof JSPackageStatement originalStatement &&
           Objects.equals(jsPackage.getQualifiedName(), originalStatement.getQualifiedName());
  }

  /**
   * In the smart completion, accepts only the variants that are assignable to the expected type.
   */
  @Override
  public boolean addResult(@Nullable PsiElement element, @Nullable ResolveState state, @Nullable PsiElement placeTopParent) {
    JSType expectedType = getSmartCompletionExpectedType();
    if (expectedType != null &&
        !isAcceptableVariant(element, expectedType)) {
      return !isOverflow();
    }
    return super.addResult(element, state, placeTopParent);
  }

  private boolean isAcceptableVariant(@Nullable PsiElement element, @NotNull JSType expectedType) {
    if (element instanceof JSFunction function && !function.isGetProperty()) {
      if (expectedType instanceof JSPrimitiveFunctionType) return true;
      JSType returnType = ActionScriptResolveUtil.getReturnTypeInContext(function, ActionScriptResolveUtil.getScopeInOriginalTree(place));
      if (returnType != null) {
        return JSTypeUtils.typeCanBeAssignedWithoutCoercion(expectedType, returnType) &&
               expectedType.isDirectlyAssignableType(returnType, mySmartCompletionInheritanceProcessingContext);
      }
    }
    return isAcceptableVariant(element, expectedType, mySmartCompletionInheritanceProcessingContext);
  }

  private @Nullable JSType getSmartCompletionExpectedType() {
    if (!mySmartCompletionExpectedTypeComputed) {
      mySmartCompletionExpectedTypeComputed = true;
      if (place instanceof JSReferenceExpression reference && JSCompletionContributor.getInstance().isDoingSmartCodeCompleteAction()) {
        mySmartCompletionExpectedType = JSDialectSpecificHandlersFactory.findExpectedType(reference);
        if (mySmartCompletionExpectedType != null) {
          mySmartCompletionInheritanceProcessingContext = JSSmartCompletionVariantsHandler.initProcessingContext(place);
        }
      }
    }
    return mySmartCompletionExpectedType;
  }

  @Override
  protected @Nullable LookupElement createLookupItem(@Nullable PsiElement namedElement,
                                                     @NotNull String name,
                                                     @NotNull JSLookupPriority priority,
                                                     @NotNull JSLookupContext lookupContext,
                                                     boolean hasExoticName) {
    LookupElement item = super.createLookupItem(namedElement, name, priority, lookupContext, hasExoticName);
    return item == null ? null : withClassLocation(item, namedElement);
  }

  /**
   * Shows the file name or the library name of a class, because several libraries can contain the class.
   */
  public static @NotNull LookupElement withClassLocation(@NotNull LookupElement item, @Nullable PsiElement element) {
    if (!(element instanceof JSClass)) return item;
    return new ClassLocationDecorator(item, JSItemPresentation.getFileName(element.getContainingFile(), true, false, false));
  }

  /**
   * Returns one variant for each qualified name, because the variants with the same short name need different imports.
   * The JavaScript sink returns only one variant for each short name.
   */
  @Override
  public @NotNull List<LookupElement> getResultsAsObjects() {
    List<PsiElement> results = getResults();
    if (results == null) return Collections.emptyList();

    Set<String> namesFromSmartCompletion = JSCompletionContributor.getInstance().getAlreadyUsedClassesSet();
    String parameterName = getReferencedParameterName();
    QualifiedNameMerger merger = new QualifiedNameMerger();
    for (int i = 0; i < results.size(); i++) {
      PsiElement result = results.get(i);
      String name = getPresentableName(result);
      if (name == null || namesFromSmartCompletion != null && namesFromSmartCompletion.contains(name)) continue;

      JSLookupPriority priority = JSDialectSpecificHandlersFactory.forElement(result).getSpecificCompletionVariantPriority(result);
      if (priority == null) {
        priority = JSLookupPriority.getSameFileValue(name.equals(parameterName), getNestingLevelForResultElement(result, i));
      }
      if (!merger.addResult(result, name, priority, BaseJSSymbolProcessor.MatchType.COMPLETE, null)) break;
    }
    return merger.values();
  }

  private @Nullable String getReferencedParameterName() {
    if (!(place instanceof JSReferenceExpression reference) || !(place.getParent() instanceof JSArgumentList argumentList)) return null;
    JSParameterItem parameter = ActionScriptResolveUtil.findParameterForUsedArgument(reference, argumentList);
    return parameter != null ? parameter.getName() : null;
  }

  private final class QualifiedNameMerger extends JSLookupElementMerger {
    private QualifiedNameMerger() {
      super(ActionScriptCompletionResultSink.this.place, (element, priority) -> true, JSCompletionUtil.getCompletionLimit(), true);
    }

    @Override
    protected boolean areOverloads(@NotNull Collection<JSLookupElementInfo> infos, @NotNull JSLookupElementInfo.FunctionType type) {
      return true;
    }

    @Override
    protected @NotNull Collection<LookupElement> mergeOverloads(@NotNull String name,
                                                                @NotNull Collection<JSLookupElementInfo> infos,
                                                                boolean firstOverloadOnly) {
      Set<String> qualifiedNames = new HashSet<>();
      List<LookupElement> result = new ArrayList<>();
      for (JSLookupElementInfo info : infos) {
        if (qualifiedNames.add(getQualifiedName(info.getElement(), name))) {
          ContainerUtil.addIfNotNull(result, info.toLookupElement());
        }
      }
      return result;
    }

    private static @Nullable String getQualifiedName(@Nullable PsiElement element, @NotNull String name) {
      if (element instanceof JSFunction function && function.isConstructor() &&
          ActionScriptResolveUtil.findParent(function) instanceof JSClass jsClass) {
        return jsClass.getQualifiedName();
      }
      return element instanceof JSQualifiedNamedElement qualifiedElement ? qualifiedElement.getQualifiedName() : name;
    }

    @Override
    protected @NotNull JSLookupElementInfoImpl createMergeInfo(@Nullable PsiElement element,
                                                               @NotNull String name,
                                                               @NotNull JSLookupPriority priority,
                                                               @NotNull BaseJSSymbolProcessor.MatchType matchType,
                                                               @Nullable JSTypeSubstitutor typeSubstitutor) {
      return new JSLookupElementInfoImpl(element, name, priority, matchType, new JSLookupContext(myPlace, typeSubstitutor)) {
        @Override
        public @Nullable LookupElement toLookupElement() {
          return createLookupItem(myElement, myName, myPriority, myLookupContext, JSLookupUtilImpl.isExoticName(myName));
        }
      };
    }
  }

  @Override
  public void startingParent(PsiElement parent, boolean isToProcessMembers) {
    if (parent instanceof ActionScriptClassBase<?>) {
      List<PsiElement> results = getResults();
      // If the parent is the last result, give it the priority of its members. The members are visited later.
      int scopeBound = results == null ? 0 :
                       !results.isEmpty() && results.get(results.size() - 1) == parent ? results.size() - 1 : results.size();
      if (scopeBound > 0) myCurrentNestingLevel++;
      return;
    }
    super.startingParent(parent, isToProcessMembers);
  }

  static final class ClassLocationDecorator extends LookupElementDecorator<LookupElement> {
    private final @NotNull String myLocation;

    private ClassLocationDecorator(@NotNull LookupElement delegate, @NotNull String location) {
      super(delegate);
      myLocation = location;
    }

    @Override
    public void renderElement(@NotNull LookupElementPresentation presentation) {
      super.renderElement(presentation);
      presentation.setTypeText(myLocation);
    }

    @Override
    public @Nullable LookupElementRenderer<? extends LookupElement> getExpensiveRenderer() {
      LookupElementRenderer<LookupElement> renderer = (LookupElementRenderer<LookupElement>)getDelegate().getExpensiveRenderer();
      if (renderer == null) return null;
      return new LookupElementRenderer<>() {
        @Override
        public void renderElement(LookupElement element, LookupElementPresentation presentation) {
          renderer.renderElement(getDelegate(), presentation);
          presentation.setTypeText(myLocation);
        }
      };
    }
  }

  public static boolean isAcceptableVariant(PsiElement element, @NotNull JSType expectedType, ProcessingContext processingContext) {
    if (expectedType instanceof JSPrimitiveFunctionType &&
        element instanceof JSFunction &&
        !((JSFunction)element).isGetProperty()
       ) {
      return true;
    }

    JSType elementType =
      element instanceof JSVariable
      ? ((JSVariable)element).getJSType()
      : element instanceof JSFunction
      ? JSFunctionImpl.evaluateReturnTypeFromHierarchy((JSFunction)element)
      : null;

    if (elementType == null) return false;

    String typeText = elementType.getTypeText();
    Boolean aBoolean = (Boolean)processingContext.get(typeText);
    if (aBoolean == Boolean.TRUE) return true;
    if (aBoolean == Boolean.FALSE) return false;

    boolean result = JSTypeUtils.typeCanBeAssignedWithoutCoercion(expectedType, elementType) && expectedType.isDirectlyAssignableType(elementType, processingContext);

    processingContext.put(typeText, result ? Boolean.TRUE: Boolean.FALSE); // TODO: we might cache type instances to avoid confusion with the same short name
    return result;
  }

  public boolean skipTopLevelItems() {
    return place instanceof JSReferenceExpression &&
           !ActionScriptResolveUtil.isExprInTypeContext((JSReferenceExpression)place) &&
           myMatcher != null &&
           myMatcher.getPrefix().isEmpty() &&
           !(place.getContainingFile() instanceof PsiCodeFragment);
  }

  public boolean needTopLevelClassName(String name) {
    return myMatcher == null || myMatcher.prefixMatches(name);
  }
}
