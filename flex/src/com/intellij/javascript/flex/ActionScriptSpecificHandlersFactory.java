// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex;

import com.intellij.javascript.flex.index.ActionScriptCustomIndexer;
import com.intellij.javascript.flex.resolve.ActionScriptClassResolver;
import com.intellij.javascript.flex.resolve.ActionScriptImportHandler;
import com.intellij.javascript.flex.resolve.ActionScriptQualifiedItemProcessor;
import com.intellij.javascript.flex.resolve.ActionScriptReferenceExpressionResolver;
import com.intellij.javascript.flex.resolve.ActionScriptResolveProcessor;
import com.intellij.javascript.flex.resolve.ActionScriptSinkResolveProcessor;
import com.intellij.javascript.flex.resolve.ActionScriptTypeEvaluator;
import com.intellij.javascript.flex.resolve.ActionScriptTypeGuardEvaluator;
import com.intellij.javascript.flex.resolve.ActionScriptTypeHelper;
import com.intellij.lang.javascript.completion.JSLookupPriority;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.flex.ActionScriptExpectedTypeEvaluator;
import com.intellij.lang.javascript.flex.XmlBackedJSClassImpl;
import com.intellij.lang.javascript.index.JSCustomIndexer;
import com.intellij.lang.javascript.index.JSIndexContentBuilder;
import com.intellij.lang.javascript.psi.ExpectedTypeEvaluator;
import com.intellij.lang.javascript.psi.JSExpectedTypeKind;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSSourceElement;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceListMember;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.impl.JSReferenceExpressionImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSClassResolver;
import com.intellij.lang.javascript.psi.resolve.JSEvaluateContext;
import com.intellij.lang.javascript.psi.resolve.JSGenericTypesEvaluator;
import com.intellij.lang.javascript.psi.resolve.JSImportHandler;
import com.intellij.lang.javascript.psi.resolve.JSResolveProcessorEx;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSSinkResolveProcessor;
import com.intellij.lang.javascript.psi.resolve.JSTypeGuardEvaluator;
import com.intellij.lang.javascript.psi.resolve.JSTypeHelper;
import com.intellij.lang.javascript.psi.resolve.QualifiedItemProcessor;
import com.intellij.lang.javascript.psi.resolve.ResolveResultSink;
import com.intellij.lang.javascript.psi.resolve.ResultSink;
import com.intellij.lang.javascript.psi.resolve.complexity.JSEvaluationTask;
import com.intellij.lang.javascript.psi.resolve.processors.JSQualifiedItemProcessor;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.lang.javascript.refactoring.JSVisibilityUtil;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveResult;
import com.intellij.psi.ResolveState;
import com.intellij.psi.impl.source.resolve.ResolveCache;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/**
 * @author Konstantin.Ulitin
 */
public final class ActionScriptSpecificHandlersFactory extends JSDialectSpecificHandlersFactory {
  /**
   * Returns null for a package statement, because a package statement is not a statement anchor.
   */
  @Override
  public @Nullable PsiElement adjustStatementAnchor(@Nullable JSSourceElement currentAnchor, @NotNull PsiElement referenceExpression) {
    return currentAnchor instanceof JSPackageStatement ? null : currentAnchor;
  }

  @Override
  public @NotNull JSEvaluationTask evaluateElementType(@NotNull PsiElement element, @NotNull JSEvaluateContext context) {
    return ActionScriptTypeEvaluator.evaluate(element, context);
  }

  @Override
  public @NotNull JSTypeGuardEvaluator getTypeGuardEvaluator() {
    return ActionScriptTypeGuardEvaluator.INSTANCE;
  }

  @Override
  public @NotNull ResolveCache.PolyVariantResolver<JSReferenceExpressionImpl> createReferenceExpressionResolver(@NotNull JSReferenceExpressionImpl referenceExpression,
                                                                                                                boolean ignorePerformanceLimits) {
    return new ActionScriptReferenceExpressionResolver(referenceExpression, ignorePerformanceLimits);
  }

  public static @Nullable JSType findActionScriptExpectedType(@NotNull JSExpression parent) {
    return new ActionScriptExpectedTypeEvaluator(parent,  JSExpectedTypeKind.EXPECTED).findExpectedType();
  }

  @Override
  protected @NotNull ExpectedTypeEvaluator newExpectedTypeEvaluator(@NotNull PsiElement parent,
                                                                    @NotNull JSExpectedTypeKind expectedTypeKind) {
    return new ActionScriptExpectedTypeEvaluator(parent, expectedTypeKind);
  }

  @Override
  public @Nullable JSLookupPriority getSpecificCompletionVariantPriority(final @NotNull PsiElement element) {
    if (element instanceof JSQualifiedNamedElement) {
      final String qName = ((JSQualifiedNamedElement)element).getQualifiedName();
      if (qName != null && "avmplus".equals(StringUtil.getPackageName(qName))) {
        return JSLookupPriority.NO_RELEVANT_SMARTNESS_PRIORITY;
      }
    }

    return null;
  }

  @Override
  public @NotNull JSClassResolver getClassResolver() {
    return ActionScriptClassResolver.getInstance();
  }

  @Override
  public @NotNull JSImportHandler getImportHandler() {
    return ActionScriptImportHandler.getInstance();
  }

  @Override
  public @NotNull JSTypeHelper getTypeHelper() {
    return ActionScriptTypeHelper.getInstance();
  }

  @Override
  public @NotNull JSCustomIndexer createCustomIndexer(@NotNull PsiFile file, @NotNull JSIndexContentBuilder indexBuilder) {
    return new ActionScriptCustomIndexer(file, indexBuilder);
  }

  @Override
  public @NotNull JSSinkResolveProcessor createSinkResolveProcessor(@NotNull ResultSink resultSink) {
    return new ActionScriptSinkResolveProcessor<>(resultSink);
  }

  @Override
  public ResolveResult @NotNull [] resolveUnqualified(@NotNull String referenceName,
                                                      @NotNull PsiElement context,
                                                      @Nullable Boolean forceInTypeContext) {
    // the incomplete sink keeps all declarations with the same short name, and the default sink merges some of them
    ResolveResultSink sink = new ResolveResultSink(context, referenceName, false, true);
    ActionScriptSinkResolveProcessor<?> resolveProcessor =
      new ActionScriptSinkResolveProcessor<>(referenceName, context, sink) {
        @Override
        public boolean execute(@NotNull PsiElement element, @NotNull ResolveState state) {
          if (!(element instanceof JSQualifiedNamedElement)) return true;
          super.execute(element, state);
          return true;
        }
      };
    resolveProcessor.setNeedsAllVariants();
    resolveProcessor.setForceImportsForPlace(!(context instanceof JSReferenceExpressionImpl));
    ActionScriptResolveUtil.doProcessLocalDeclarations(context, null, resolveProcessor, true, false, forceInTypeContext);
    return uniqueResultsByQualifiedName(resolveProcessor.getResultsAsResolveResults());
  }

  @Override
  public <T extends ResultSink> QualifiedItemProcessor<T> createQualifiedItemProcessor(@NotNull T sink, @NotNull PsiElement place) {
    return super.createQualifiedItemProcessor(sink, place);
  }

  @Override
  public @NotNull JSQualifiedItemProcessor createJSQualifiedItemProcessor(@NotNull ResultSink sink, @NotNull PsiElement place) {
    return new ActionScriptQualifiedItemProcessor<>(sink);
  }

  @Override
  public @NotNull JSGenericTypesEvaluator getGenericTypeEvaluator() {
    return JSGenericTypesEvaluator.NO_OP;
  }

  @Override
  public @NotNull JSResolveProcessorEx createJSResolveProcessorEx(
    @Nullable String name,
    @Nullable PsiElement place,
    @NotNull BiFunction<? super @NotNull PsiElement, ? super @NotNull ResolveState, Boolean> executeHandler
  ) {
    return new ActionScriptResolveProcessor(name, place) {
      @Override
      public boolean execute(@NotNull PsiElement element, @NotNull ResolveState state) {
        return executeHandler.apply(element, state);
      }
    };
  }

  @Override
  public boolean isAccessible(@NotNull PsiElement subject,
                              @NotNull JSAttributeList.AccessType accessType,
                              @Nullable JSClass subjectClass,
                              @NotNull PsiElement from,
                              @NotNull JSVisibilityUtil.Options options) {
    Boolean accessible = isTopLevelDeclarationAccessible(subject, accessType, from, options);
    if (accessible != null) return accessible;
    if (accessType == JSAttributeList.AccessType.PACKAGE_LOCAL && ActionScriptDialectDetector.isActionScript(subject)) {
      // the JavaScript method does not know the package statements
      JSClass memberClass = subjectClass != null ? subjectClass : ActionScriptResolveUtil.getMemberContainingClass(subject);
      return memberClass == null ||
             JSVisibilityUtil.isAccessible(memberClass, (JSAttributeList)null, null, from, options) &&
             areInTheSamePackage(memberClass, from, options);
    }
    return super.isAccessible(subject, accessType, subjectClass, from, options);
  }

  @Override
  public boolean isAccessible(@NotNull PsiElement subject,
                              @NotNull String namespace,
                              @Nullable JSClass subjectClass,
                              @NotNull PsiElement from,
                              @NotNull JSVisibilityUtil.Options options) {
    Boolean accessible = isTopLevelDeclarationAccessible(subject, namespace, from, options);
    return accessible != null ? accessible : super.isAccessible(subject, namespace, subjectClass, from, options);
  }

  /**
   * Applies the ActionScript rules to a file-local symbol and to a declaration outside a class.
   *
   * @param accessTypeOrNamespace a {@link JSAttributeList.AccessType} or the name of a namespace
   * @return null if the rules for a class member apply
   */
  private static @Nullable Boolean isTopLevelDeclarationAccessible(@NotNull PsiElement subject,
                                                                   @NotNull Object accessTypeOrNamespace,
                                                                   @NotNull PsiElement from,
                                                                   @NotNull JSVisibilityUtil.Options options) {
    if (ActionScriptResolveUtil.isFileLocalSymbol(subject) &&
        (options.getOverriddenPackage(subject) != null ||
         options.getOverriddenPackage(from) != null ||
         subject.getContainingFile() != from.getContainingFile())) {
      return false;
    }
    if (!(subject instanceof JSQualifiedNamedElement) ||
        JSUtils.getMemberContainingClass(subject) != null ||
        !ActionScriptDialectDetector.isActionScript(subject)) {
      return null;
    }
    if (from.getParent() instanceof JSReferenceListMember &&
        from.getContainingFile() instanceof JSFile file &&
        XmlBackedJSClassImpl.isImplementsAttribute(file)) {
      return accessTypeOrNamespace == JSAttributeList.AccessType.PUBLIC;
    }
    // each element of each namespace is accessible if the code has the 'use namespace' statement
    return accessTypeOrNamespace == JSAttributeList.AccessType.PUBLIC ||
           accessTypeOrNamespace == JSAttributeList.AccessType.PACKAGE_LOCAL && areInTheSamePackage(subject, from, options) ||
           accessTypeOrNamespace instanceof String;
  }

  private static boolean areInTheSamePackage(@NotNull PsiElement element1,
                                             @NotNull PsiElement element2,
                                             @NotNull JSVisibilityUtil.Options options) {
    return !JSPsiImplUtils.differentPackageName(getPackageName(element1, options), getPackageName(element2, options));
  }

  private static String getPackageName(@NotNull PsiElement element, @NotNull JSVisibilityUtil.Options options) {
    String packageName = options.getOverriddenPackage(element);
    if (packageName != null) return packageName;
    // a JSClass can be an UnexistingClass
    return element instanceof JSClass jsClass
           ? StringUtil.getPackageName(jsClass.getQualifiedName())
           : ActionScriptResolveUtil.getPackageNameFromPlace(element);
  }
}
