// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInsight.daemon.ImplicitUsageProvider;
import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.codeInspection.InspectionManager;
import com.intellij.codeInspection.InspectionProfileEntry;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ex.InspectionProfileImpl;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.inspections.JSMethodCanBeStaticInspection;
import com.intellij.lang.javascript.psi.JSBlockStatement;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSRecursiveWalkingElementVisitor;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSThisExpression;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSSuperExpression;
import com.intellij.lang.javascript.psi.impl.JSFunctionBaseImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ImplicitJSVariableImpl;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.stubs.JSImplicitElement;
import com.intellij.lang.javascript.validation.JSAnnotatorProblemReporter;
import com.intellij.lang.javascript.validation.fixes.ActionScriptMakeMethodStaticFix;
import com.intellij.openapi.util.Condition;
import com.intellij.profile.codeInspection.InspectionProjectProfileManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Reports the ActionScript and MXML methods that can be static, with the ActionScript fix.
 * It uses the profile entry of {@link JSMethodCanBeStaticInspection}.
 * That inspection does not find the methods of MXML, and its fix does not support ActionScript.
 */
final class ActionScriptMethodCanBeStaticChecker {
  static final String TOOL_ID = InspectionProfileEntry.getShortName(JSMethodCanBeStaticInspection.class.getSimpleName());

  private ActionScriptMethodCanBeStaticChecker() {
  }

  static void check(@NotNull JSFunction function, @NotNull JSAnnotatorProblemReporter reporter) {
    PsiElement nameIdentifier = function.getNameIdentifier();
    InspectionProfileImpl profile = InspectionProjectProfileManager.getInstance(function.getProject()).getCurrentProfile();
    if (nameIdentifier == null ||
        !(profile.getUnwrappedTool(TOOL_ID, function) instanceof JSMethodCanBeStaticInspection inspection) ||
        !canBeStatic(function, inspection.myOnlyPrivate)) {
      return;
    }
    reporter.registerProblem(function, nameIdentifier.getTextRange(), JavaScriptBundle.message("js.method.can.be.static"), null, TOOL_ID,
                             new LocalQuickFix[]{new ActionScriptMakeMethodStaticFix()}, IntentionAction.EMPTY_ARRAY);
  }

  private static boolean canBeStatic(@NotNull JSFunction function, boolean onlyPrivate) {
    JSClass jsClass = ActionScriptResolveUtil.getMemberContainingClass(function);
    if (jsClass == null || jsClass.isInterface() || jsClass.getName() == null) return false;

    JSAttributeList attributeList = function.getAttributeList();
    if (attributeList == null ||
        attributeList.hasModifier(JSAttributeList.ModifierType.STATIC) ||
        attributeList.hasModifier(JSAttributeList.ModifierType.OVERRIDE) ||
        onlyPrivate && attributeList.getAccessType() != JSAttributeList.AccessType.PRIVATE) {
      return false;
    }
    if (function.isConstructor() || "toString".equals(function.getName())) return false;
    if (!attributeList.hasModifier(JSAttributeList.ModifierType.FINAL)) {
      JSAttributeList classAttributeList = jsClass.getAttributeList();
      if (ActionScriptPsiImplUtil.findAttributeByName(classAttributeList, "Abstract") != null) return false;
    }

    JSBlockStatement body = function.getBlock();
    if (body == null || body.getStatementListItems().length == 0) return false;

    for (Condition<PsiElement> condition : InspectionManager.CANT_BE_STATIC_EXTENSION.getExtensions()) {
      if (condition.value(function)) return false;
    }
    if (dependsOnInstance(function)) return false;
    for (ImplicitUsageProvider usageProvider : ImplicitUsageProvider.EP_NAME.getExtensionList()) {
      if (usageProvider.isImplicitUsage(function)) return false;
    }
    return ActionScriptResolveUtil.iterateOverrides(function, (elements, scope, className) -> false, true) &&
           !JSInheritanceUtil.participatesInMemberHierarchy(function);
  }

  private static boolean dependsOnInstance(@NotNull JSFunction function) {
    InstanceReferenceVisitor visitor = new InstanceReferenceVisitor(function);
    function.acceptChildren(visitor);
    return visitor.myDependsOnInstance;
  }

  private static final class InstanceReferenceVisitor extends JSRecursiveWalkingElementVisitor implements ActionScriptElementVisitor {
    private final JSFunction myFunction;
    private boolean myDependsOnInstance;

    private InstanceReferenceVisitor(@NotNull JSFunction function) {
      myFunction = function;
    }

    @Override
    public void visitElement(@NotNull PsiElement element) {
      if (!myDependsOnInstance) super.visitElement(element);
    }

    @Override
    public void visitJSThisExpression(@NotNull JSThisExpression node) {
      myDependsOnInstance = true;
    }

    @Override
    public void visitJSSuperExpression(@NotNull JSSuperExpression superExpression) {
      myDependsOnInstance = true;
    }

    @Override
    public void visitJSReferenceExpression(@NotNull JSReferenceExpression node) {
      if (node.getQualifier() == null && !JSResolveUtil.isSelfReference(node)) {
        ResolveResult[] results = node.multiResolve(false);
        if (results.length == 0) myDependsOnInstance = true;
        for (ResolveResult result : results) {
          if (!result.isValidResult() || isInstanceMember(result.getElement())) myDependsOnInstance = true;
        }
      }
      super.visitJSReferenceExpression(node);
    }

    @Override
    public boolean visitAsFunction(@NotNull JSFunction nestedFunction) {
      Set<String> externalNames = new HashSet<>();
      ((JSFunctionBaseImpl<?>)nestedFunction).addReferencedExternalNames(externalNames);
      if (!externalNames.isEmpty()) myDependsOnInstance = true;
      return true;
    }

    private boolean isInstanceMember(@Nullable PsiElement element) {
      if (element instanceof ImplicitJSVariableImpl variable) {
        return "hostComponent".equals(variable.getName()) || "outerDocument".equals(variable.getName());
      }
      if (element instanceof JSAttributeListOwner owner && !(element instanceof JSClass)) {
        JSAttributeList attributeList = owner.getAttributeList();
        return attributeList != null &&
               !attributeList.hasModifier(JSAttributeList.ModifierType.STATIC) &&
               !JSResolveUtil.isConstructorFunction(element) &&
               element != myFunction &&
               ActionScriptResolveUtil.findParent(element) instanceof JSClass;
      }
      return element instanceof JSImplicitElement implicitElement && implicitElement.getType() == JSImplicitElement.Type.Tag;
    }
  }
}
