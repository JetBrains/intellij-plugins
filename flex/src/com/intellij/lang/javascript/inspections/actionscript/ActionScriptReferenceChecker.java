// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInsight.highlighting.ReadWriteAccessDetector;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.util.InspectionMessage;
import com.intellij.javascript.flex.mxml.FlexCommonTypeNames;
import com.intellij.lang.javascript.DialectOptionHolder;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.ecmascript6.JSInsertThisFix;
import com.intellij.lang.javascript.findUsages.JSReadWriteAccessDetector;
import com.intellij.lang.javascript.flex.AddImportECMAScriptClassOrFunctionAction;
import com.intellij.lang.javascript.flex.FlexModuleType;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.JSArgumentList;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSDefinitionExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.e4x.JSE4XNamespaceReference;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackage;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceListMember;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveResult;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSAnyType;
import com.intellij.lang.javascript.refactoring.JSVisibilityUtil;
import com.intellij.lang.javascript.validation.JSProblemReporter;
import com.intellij.lang.javascript.validation.TypedJSReferenceChecker;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateClassOrInterfaceFix;
import com.intellij.lang.javascript.validation.fixes.ActionScriptMakeMethodStaticFix;
import com.intellij.lang.javascript.validation.fixes.ActionScriptSetElementVisibilityFix;
import com.intellij.lang.javascript.validation.fixes.CreateFlexMobileViewIntentionAndFix;
import com.intellij.lang.javascript.validation.fixes.CreateJSEventMethod;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateFunctionFromArgumentIntentionAction;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateFunctionIntentionAction;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateParameterIntentionAction;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateVariableIntentionAction;
import com.intellij.lang.javascript.validation.fixes.CreateJSFunctionFromArgumentIntentionAction;
import com.intellij.lang.javascript.validation.fixes.CreateJSParameterIntentionAction;
import com.intellij.lang.javascript.validation.fixes.CreateJSPropertyAccessorIntentionAction;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.module.ModuleType;
import com.intellij.openapi.module.ModuleUtilCore;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveResult;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.ArrayUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ActionScriptReferenceChecker extends TypedJSReferenceChecker {
  public ActionScriptReferenceChecker(@NotNull JSProblemReporter<?> reporter) {
    super(reporter);
  }

  @Override
  protected @Nullable LocalQuickFix getPreferredQuickFixForUnresolvedRef(final PsiElement nameIdentifier) {
    final Module module = ModuleUtilCore.findModuleForPsiElement(nameIdentifier);
    if (module == null || ModuleType.get(module) != FlexModuleType.getInstance()) return null;

    final String conditionalCompilerDefinitionName = getPotentialConditionalCompilerDefinitionName(nameIdentifier);
    if (conditionalCompilerDefinitionName != null) {
      return new DeclareConditionalCompilerDefinitionFix(module, conditionalCompilerDefinitionName);
    }

    final JSCallExpression callExpression = PsiTreeUtil.getParentOfType(nameIdentifier, JSCallExpression.class);
    if (callExpression == null) return null;

    if (JSResolveUtil.isEventListenerCall(callExpression)) {
      final JSExpression[] params = callExpression.getArguments();

      if (params.length >= 2 && PsiTreeUtil.isAncestor(params[1], nameIdentifier, true)) {
        return new CreateJSEventMethod(nameIdentifier.getText(), () -> {
          PsiElement responsibleElement = null;
          if (params[0] instanceof JSReferenceExpression) {
            responsibleElement = ((JSReferenceExpression)params[0]).getQualifier();
          }

          return responsibleElement == null ? FlexCommonTypeNames.FLASH_EVENT_FQN : responsibleElement.getText();
        });
      }
    }
    else if (needsFlexMobileViewAsFirstArgument(callExpression)) {
      final JSExpression[] params = callExpression.getArguments();

      if (params.length >= 1 && PsiTreeUtil.isAncestor(params[0], nameIdentifier, true)) {
        final String contextPackage = ActionScriptResolveUtil.getPackageNameFromPlace(callExpression);
        final String fqn = StringUtil.getQualifiedName(contextPackage, nameIdentifier.getText());

        final CreateFlexMobileViewIntentionAndFix fix = new CreateFlexMobileViewIntentionAndFix(fqn, nameIdentifier, true);
        fix.setCreatedClassFqnConsumer(fqn1 -> {
          final String packageName = StringUtil.getPackageName(fqn1);
          if (StringUtil.isNotEmpty(packageName) && !packageName.equals(contextPackage)) {
            ImportUtils.doImport(nameIdentifier, fqn1, true);
          }
        });
        return fix;
      }
    }

    return null;
  }

  /**
   * Returns null instead of {@link ProblemHighlightType#LIKE_UNKNOWN_SYMBOL}, because ActionScript does not report such a reference.
   */
  @Override
  public @Nullable ProblemHighlightType getUnresolvedReferenceHighlightType(@NotNull JSReferenceExpression node) {
    ProblemHighlightType type = calcUnresolvedReferenceHighlightType(node);
    return type == ProblemHighlightType.LIKE_UNKNOWN_SYMBOL ? null : type;
  }

  @Override
  protected boolean suggestCreateVarFromUsage(JSReferenceExpression node) {
    JSExpression qualifier = node.getQualifier();
    JSClass targetClass = qualifier == null
                          ? ActionScriptResolveUtil.getClassOfContext(node)
                          : qualifier instanceof JSReferenceExpression
                            ? ActionScriptResolveUtil.findClassOfQualifier(qualifier, node.getContainingFile())
                            : null;
    return targetClass == null || !targetClass.isInterface();
  }

  private @Nullable ProblemHighlightType calcUnresolvedReferenceHighlightType(@NotNull JSReferenceExpression node) {
    JSExpression qualifier = node.getQualifier();

    if (qualifier != null) {
      final PsiFile containingFile = node.getContainingFile();
      JSType type = null;
      boolean checkType = false;

      if (qualifier instanceof JSReferenceExpression) {
        ResolveResult[] results = ((JSReferenceExpression)qualifier).multiResolve(false);

        if (results.length != 0) {
          PsiElement resultElement = results[0].getElement();
          if (resultElement instanceof JSPackage) return ProblemHighlightType.ERROR;
          type = getResolveResultType(qualifier, resultElement);
          checkType = true;
        }
      }
      else {
        type = JSResolveUtil.getExpressionJSType(qualifier);
        checkType = true;
      }
      if (checkType && (type instanceof JSAnyType || type == null)) {
        return ProblemHighlightType.LIKE_UNKNOWN_SYMBOL;
      }

      JSClass jsClass = ActionScriptResolveUtil.findClassOfQualifier(qualifier, containingFile);
      if (jsClass == null) {
        return ProblemHighlightType.ERROR;
      }

      final JSAttributeList attributeList = jsClass.getAttributeList();
      if (attributeList == null || !attributeList.hasModifier(JSAttributeList.ModifierType.DYNAMIC)) {
        return ProblemHighlightType.ERROR;
      }

      final String qualifiedName = jsClass.getQualifiedName();
      if ("Error".equals(qualifiedName) || "Date".equals(qualifiedName)) {
        return ProblemHighlightType.GENERIC_ERROR_OR_WARNING;
      }
    }

    return super.getUnresolvedReferenceHighlightType(node);
  }

  private static @Nullable String getPotentialConditionalCompilerDefinitionName(final PsiElement identifier) {
    final PsiElement parent1 = identifier.getParent();
    final PsiElement parent2 = parent1 == null ? null : parent1.getParent();
    final PsiElement parent3 = parent2 == null ? null : parent2.getParent();
    if (parent1 instanceof JSReferenceExpression && ((JSReferenceExpression)parent1).getQualifier() == null &&
        parent2 instanceof JSE4XNamespaceReference &&
        parent3 instanceof JSReferenceExpression && ((JSReferenceExpression)parent3).getQualifier() == null) {
      return getNormalizedConditionalCompilerDefinitionName(parent3.getText());
    }
    return null;
  }

  private static boolean needsFlexMobileViewAsFirstArgument(final JSCallExpression callExpression) {
    final JSExpression methodExpr = callExpression.getMethodExpression();
    final PsiElement function = methodExpr instanceof JSReferenceExpression ? ((JSReferenceExpression)methodExpr).resolve() : null;
    final PsiElement clazz =
      function instanceof JSFunction && ArrayUtil.contains(((JSFunction)function).getName(), "pushView", "replaceView")
      ? function.getParent()
      : null;
    return clazz instanceof JSClass && "spark.components.ViewNavigator".equals(((JSClass)clazz).getQualifiedName());
  }

  @Override
  protected @NotNull LocalQuickFix createClassOrInterfaceFix(@NotNull JSReferenceExpression referenceExpression, boolean isInterface) {
    return new ActionScriptCreateClassOrInterfaceFix(referenceExpression, isInterface, null, null);
  }

  @Override
  protected @NotNull LocalQuickFix createClassFromNewFix(@NotNull JSReferenceExpression referenceExpression,
                                                         @Nullable JSArgumentList argumentList,
                                                         @Nullable JSType expectedType) {
    return new ActionScriptCreateClassOrInterfaceFix(referenceExpression, false, argumentList, expectedType);
  }

  @Override
  protected boolean addCreateFromUsageFixes(JSReferenceExpression node,
                                            ResolveResult[] resolveResults,
                                            @NotNull List<? super @NotNull LocalQuickFix> fixes,
                                            boolean inTypeContext,
                                            boolean ecma) {
    final PsiElement nodeParent = node.getParent();
    final JSExpression qualifier = node.getQualifier();
    final String referencedName = node.getReferenceName();

    inTypeContext = super.addCreateFromUsageFixes(node, resolveResults, fixes, inTypeContext, true);
    // the JavaScript checker does not see the class of an MXML file, so it suggests a variable instead of a field
    boolean fieldInMxml = qualifier == null &&
                          JSResolveUtil.getClassOfContext(node) == null &&
                          ActionScriptResolveUtil.getClassOfContext(node) != null;
    boolean fieldAdded = false;
    for (int i = 0; i < fixes.size(); i++) {
      Object fix = fixes.get(i);
      if (fix instanceof CreateJSParameterIntentionAction && referencedName != null) {
        fixes.set(i, new ActionScriptCreateParameterIntentionAction(node, referencedName));
      }
      else if (fix instanceof CreateJSFunctionFromArgumentIntentionAction) {
        fixes.set(i, new ActionScriptCreateFunctionFromArgumentIntentionAction(referencedName, qualifier));
      }
      else if (fieldInMxml && fix instanceof ActionScriptCreateVariableIntentionAction variableFix && !variableFix.isField()) {
        if (variableFix.isConstant()) {
          fixes.set(i, new ActionScriptCreateVariableIntentionAction(referencedName, true, true));
        }
        else if (!fieldAdded) {
          fixes.add(i, new ActionScriptCreateVariableIntentionAction(referencedName, true, false));
          i++;
          fieldAdded = true;
        }
      }
    }
    if (!(nodeParent instanceof JSArgumentList) && nodeParent.getParent() instanceof JSCallExpression) {
      inTypeContext = true;
    }

    if (!inTypeContext) {
      boolean getter = !(node.getParent() instanceof JSDefinitionExpression);
      fixes.add(new CreateJSPropertyAccessorIntentionAction(referencedName, getter));
    }
    if (qualifier == null) {
      boolean canHaveTypeFix = false;

      if (nodeParent instanceof JSReferenceListMember) {
        canHaveTypeFix = true;
      }
      else if (!(nodeParent instanceof JSDefinitionExpression) && resolveResults.length == 0) {
        canHaveTypeFix = true;
        fixes.add(createClassOrInterfaceFix(node, false));
        fixes.add(createClassOrInterfaceFix(node, true));
      }

      if (!inTypeContext && JSReadWriteAccessDetector.ourInstance.getExpressionAccess(node) == ReadWriteAccessDetector.Access.Read) {
        canHaveTypeFix = true;
        fixes.add(new ActionScriptCreateFunctionIntentionAction(referencedName, true));
      }

      if (canHaveTypeFix) fixes.add(new AddImportECMAScriptClassOrFunctionAction(null, node));
    }
    else if (canHaveImportTo(resolveResults)) {
      fixes.add(new AddImportECMAScriptClassOrFunctionAction(null, node));
    }
    return inTypeContext;
  }

  @Override
  protected void addCreateFromUsageFixesForCall(@NotNull JSReferenceExpression methodExpression,
                                                boolean isNewExpression,
                                                ResolveResult @NotNull [] resolveResults,
                                                @NotNull List<? super @NotNull LocalQuickFix> quickFixes) {
    if (canHaveImportTo(resolveResults)) {
      quickFixes.add(new AddImportECMAScriptClassOrFunctionAction(null, methodExpression));
    }
    if (!(isNewExpression)) {
      //foo() -> AS methods are callable without this -> method
      quickFixes.add(new ActionScriptCreateFunctionIntentionAction(methodExpression.getReferenceName(), true));
    }

    super.addCreateFromUsageFixesForCall(methodExpression, isNewExpression, resolveResults, quickFixes);
  }

  @Override
  protected void addFunctionFixes(@NotNull JSReferenceExpression node,
                                  @NotNull List<? super @NotNull LocalQuickFix> quickFixes,
                                  @Nullable String refName,
                                  DialectOptionHolder dialect,
                                  JSExpression qualifier) {
    if (qualifier != null) {
      quickFixes.add(new ActionScriptCreateFunctionIntentionAction(refName, true));
      if (refName != null) {
        addSurroundWithTypeGuardFix(qualifier, quickFixes, refName);
      }
    }
    else if (ActionScriptResolveUtil.getClassOfContext(node) != null && !JSInsertThisFix.isThisFixAvailable(node)) {
      quickFixes.add(new ActionScriptCreateFunctionIntentionAction(refName, true));
    }
  }

  @Override
  protected @NotNull LocalQuickFix createJSVariableIntentionAction(String referencedName,
                                                                   boolean isField,
                                                                   boolean isConstant,
                                                                   boolean isModuleScope) {
    return new ActionScriptCreateVariableIntentionAction(referencedName, isField, isConstant);
  }

  /**
   * Adds the create-from-usage fixes for a call qualifier, such as {@code getFoo().bar()}.
   * ActionScript knows the type of a call, but the JavaScript checker suggests no fixes for such a qualifier.
   */
  @Override
  protected void reportUnresolvedReference(ResolveResult @NotNull [] resolveResults,
                                           @NotNull JSReferenceExpression referenceExpression,
                                           @NotNull List<LocalQuickFix> quickFixes,
                                           @NotNull String message,
                                           boolean isFunction,
                                           boolean inTypeContext) {
    if (isFunction &&
        quickFixes.isEmpty() &&
        referenceExpression.getQualifier() instanceof JSCallExpression &&
        !hasInsufficientVisibilityOrArgumentMismatch(resolveResults)) {
      boolean isNewExpression = referenceExpression.getParent() instanceof JSNewExpression;
      addCreateFromUsageFixesForCall(referenceExpression, isNewExpression, resolveResults, quickFixes);
    }
    super.reportUnresolvedReference(resolveResults, referenceExpression, quickFixes, message, isFunction, inTypeContext);
  }

  /**
   * Suggests the smallest access type that makes the element accessible: protected for an inheritor, then internal, then public.
   */
  @Override
  protected void addChangeVisibilityFixes(@NotNull JSAttributeListOwner element,
                                          @NotNull JSReferenceExpression refExpr,
                                          @NotNull JSAttributeList.AccessType currentVisibility,
                                          @NotNull JSVisibilityUtil.Options options,
                                          @NotNull List<? super @NotNull LocalQuickFix> fixes) {
    JSAttributeList.AccessType visibility = currentVisibility;
    while (visibility != JSAttributeList.AccessType.PUBLIC && !JSVisibilityUtil.isAccessible(element, visibility, null, refExpr, options)) {
      visibility = switch (visibility) {
        case PRIVATE -> isInInheritor(element, refExpr)
                        ? JSAttributeList.AccessType.PROTECTED
                        : JSAttributeList.AccessType.PACKAGE_LOCAL;
        case PROTECTED -> JSAttributeList.AccessType.PACKAGE_LOCAL;
        case PACKAGE_LOCAL, PUBLIC -> JSAttributeList.AccessType.PUBLIC;
      };
    }
    fixes.add(LocalQuickFix.from(new ActionScriptSetElementVisibilityFix(element, visibility, null)));
  }

  private static boolean isInInheritor(@NotNull JSAttributeListOwner element, @NotNull PsiElement place) {
    JSClass elementClass = ActionScriptResolveUtil.getClassOfContext(element);
    JSClass placeClass = ActionScriptResolveUtil.getClassOfContext(place);
    return elementClass != null && placeClass != null && ActionScriptResolveUtil.isParentClass(placeClass, elementClass);
  }

  private static boolean hasInsufficientVisibilityOrArgumentMismatch(ResolveResult @NotNull [] resolveResults) {
    for (ResolveResult r : resolveResults) {
      if (!r.isValidResult() && r instanceof JSResolveResult jsResult) {
        JSResolveResult.ProblemKind problemKind = jsResult.getResolveProblemKind();
        if (problemKind == JSResolveResult.ProblemKind.ARGUMENT_TYPES_MISMATCH ||
            ArrayUtil.contains(problemKind, JSResolveResult.INSUFFICIENT_VISIBILITY_PROBLEM_KEYS)) {
          return true;
        }
      }
    }
    return false;
  }

  private static boolean canHaveImportTo(ResolveResult[] resolveResults) {
    if (resolveResults.length == 0) return true;
    for (ResolveResult r : resolveResults) {
      if (!r.isValidResult()) {
        if (r instanceof JSResolveResult &&
            ((JSResolveResult)r).getResolveProblemKind() == JSResolveResult.ProblemKind.QUALIFIED_NAME_IS_NOT_IMPORTED) {
          return true;
        }
        continue;
      }
      PsiElement element = r.getElement();
      if (element instanceof JSClass) return true;
      if (element instanceof JSFunction) {
        if (((JSFunction)element).isConstructor()) return true;
      }
    }
    return false;
  }

  private static @Nullable String getNormalizedConditionalCompilerDefinitionName(final String name) {
    final int colonsIndex = name.indexOf("::");
    if (colonsIndex > 0) {
      final String first = name.substring(0, colonsIndex).trim();
      final String second = name.substring(colonsIndex + "::".length()).trim();
      if (StringUtil.isJavaIdentifier(first) && StringUtil.isJavaIdentifier(second)) {
        return first + "::" + second;
      }
    }
    return null;
  }

  private static @Nullable JSType getResolveResultType(JSExpression qualifier, PsiElement resultElement) {
    if (resultElement instanceof JSVariable) { // do not evaluate initializer
      return ((JSVariable)resultElement).getJSType();
    }

    return JSResolveUtil.getExpressionJSType(qualifier);
  }
}
