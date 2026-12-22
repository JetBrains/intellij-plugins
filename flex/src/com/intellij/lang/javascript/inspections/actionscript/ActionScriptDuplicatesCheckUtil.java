// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInspection.util.InspectionMessage;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.ecmascript6.resolve.ES6PsiUtil;
import com.intellij.lang.javascript.JSElementType;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.flex.ActionScriptPsiExtensions;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSEmbeddedContent;
import com.intellij.lang.javascript.psi.JSExecutionScope;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSFunctionProperty;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSPsiNamedElementBase;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptTreeWalkUp;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSSinkResolveProcessor;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Finds the duplicate declarations of ActionScript.
 * It takes into account the namespaces, the conditional compilation, the class hierarchy and the class of an MXML file.
 */
public final class ActionScriptDuplicatesCheckUtil {
  private ActionScriptDuplicatesCheckUtil() {
  }

  /**
   * A duplicate declaration.
   *
   * @param isError          true for a compiler error, false for a warning
   * @param duplicateElement the other declaration
   */
  public record Duplicate(boolean isError, @InspectionMessage @NotNull String message, @NotNull PsiElement duplicateElement) {
  }

  public static @Nullable Duplicate checkDuplicates(@NotNull PsiElement declaration) {
    if (declaration instanceof JSVariable variable) {
      return checkDuplicatesForVariable(variable);
    }
    if (declaration instanceof JSPsiNamedElementBase namedElement) {
      String name = namedElement.getName();
      return name != null ? checkForDuplicateDeclaration(name, declaration) : null;
    }
    return null;
  }

  private static @Nullable Duplicate checkDuplicatesForVariable(@NotNull JSVariable variable) {
    PsiElement nameIdentifier = variable.getNameIdentifier();
    if (nameIdentifier == null) return null;
    PsiElement next = nameIdentifier.getNextSibling();
    // skip the outer language elements
    if (next == null || next.getNode().getElementType() instanceof JSElementType || next instanceof PsiWhiteSpace) {
      return checkForDuplicateDeclaration(nameIdentifier.getText(), variable);
    }
    return null;
  }

  private static @Nullable Duplicate checkForDuplicateDeclaration(@NotNull String name, @NotNull PsiElement decl) {
    if (JSPsiImplUtils.isCatchParameter(decl) || decl instanceof JSFunctionExpression) return null;
    JSElement exportScope = ES6PsiUtil.getExportScope(decl);
    if (exportScope == null) return null;

    PsiElement scope = PsiTreeUtil.getParentOfType(decl, JSExecutionScope.class, JSClass.class, JSObjectLiteralExpression.class,
                                                   JSPackageStatement.class, PsiFile.class);
    if (scope instanceof JSPackageStatement) return null; // a dedicated check
    if (scope instanceof JSEmbeddedContent && scope != exportScope) return null;
    if (scope instanceof JSFile && scope.getContext() != null) {
      scope = scope.getContext().getContainingFile();
    }

    PsiElement place = scope instanceof JSClass ? scope : decl;
    JSSinkResolveProcessor processor = ActionScriptPsiExtensions.getInstance().newDuplicateCheckProcessor(name, place, scope, decl);
    if (processor == null) return null;

    PsiElement parent = ActionScriptResolveUtil.findParent(decl);
    if (parent instanceof JSClass parentClass) {
      processor.getResultSink().startingParent(parent, processor.isToProcessMembers());
      processor.configureClassScope(parentClass);
    }

    PsiElement startFrom = decl;
    PsiElement lastParent = null;
    JSClass classOfContext = null;
    if (decl instanceof JSFunction && !(decl instanceof JSFunctionProperty) ||
        decl instanceof JSVariable ||
        decl instanceof JSNamespaceDeclaration) {
      processor.setProcessStatics(JSPsiImplUtils.hasModifier((JSAttributeListOwner)decl, JSAttributeList.ModifierType.STATIC));

      if (!(parent instanceof XmlBackedJSClass)) {
        // starting from the parent skips the visit of all class members and uses the name map of the parent
        if (parent instanceof JSClass) lastParent = parent;
        else if (parent != null) lastParent = parent.getFirstChild();
        startFrom = parent;
      }

      classOfContext = getClassForHierarchyCheck(decl);
      if (classOfContext != null) {
        if (parent != classOfContext) processor.configureClassScope(classOfContext);
        processor.setToProcessHierarchy(true);
      }
    }

    processor.setLocalResolve(true);
    ActionScriptTreeWalkUp.treeWalkUp(processor, startFrom, lastParent, startFrom, scope);

    List<PsiElement> results = processor.getResults();
    if (results == null) return null;
    for (PsiElement result : results) {
      if (!(result instanceof JSElement) || result == scope || !result.isValid()) continue;

      PsiElement resultParent = ActionScriptResolveUtil.findParent(result);
      if (resultParent instanceof JSQualifiedNamedElement qualifiedParent &&
          JSCommonTypeNames.OBJECT_CLASS_NAME.equals(qualifiedParent.getQualifiedName())) {
        return null;
      }

      if (classOfContext != null && scope != null) {
        boolean problemWithinScope = scope instanceof XmlFile && resultParent == ActionScriptResolveUtil.findParent(decl) ||
                                     PsiTreeUtil.findCommonParent(result, scope.getFirstChild()) == scope;
        if (!problemWithinScope) {
          String namespace = getNamespace(result);
          if (decl instanceof JSFunction && result instanceof JSFunction && getNamespace(decl).equals(namespace)) {
            return null;
          }
          if (resultParent instanceof JSClass resultClass) {
            String message = JavaScriptBundle.message("javascript.validation.message.conflicting.definition.was.found.with.the.same.name",
                                                      resultClass.getQualifiedName() + "." + name, namespace);
            return new Duplicate(isError(result, decl), message, result);
          }
        }
      }

      return new Duplicate(isError(result, decl), JavaScriptBundle.message("javascript.validation.message.duplicate.declaration"), result);
    }
    return null;
  }

  private static @Nullable JSClass getClassForHierarchyCheck(@NotNull PsiElement decl) {
    if (JSPsiImplUtils.hasModifier((JSAttributeListOwner)decl, JSAttributeList.ModifierType.OVERRIDE)) return null;
    if (JSPsiImplUtils.hasModifier((JSAttributeListOwner)decl, JSAttributeList.ModifierType.STATIC)) return null;
    return ActionScriptResolveUtil.getClassOfContext(decl);
  }

  private static @NotNull String getNamespace(@NotNull PsiElement element) {
    String namespace = "internal";
    JSAttributeList attributeList = element instanceof JSAttributeListOwner owner ? owner.getAttributeList() : null;
    if (attributeList != null) {
      JSAttributeList.AccessType accessType = attributeList.getAccessType();
      if (accessType == JSAttributeList.AccessType.PUBLIC) {
        namespace = "public";
      }
      else if (accessType == JSAttributeList.AccessType.PROTECTED || accessType == JSAttributeList.AccessType.PRIVATE) {
        namespace = "protected";
      }
      else if (accessType == JSAttributeList.AccessType.PACKAGE_LOCAL) {
        String value = ActionScriptPsiImplUtil.getNamespaceValue(attributeList);
        if (value != null) namespace = value;
      }
    }
    return namespace;
  }

  /**
   * A duplicate is a compiler error, except for a parameter and a local variable, and for two local variables.
   */
  private static boolean isError(@NotNull PsiElement result, @NotNull PsiElement decl) {
    PsiElement declParent = ActionScriptResolveUtil.findParent(decl);
    PsiElement resultParent = ActionScriptResolveUtil.findParent(result);
    return !(result instanceof JSParameter && !(decl instanceof JSParameter) ||
             decl instanceof JSParameter && !(result instanceof JSParameter) ||
             decl instanceof JSVariable && !(decl instanceof JSParameter) && result instanceof JSVariable &&
             isLocalVariable(declParent) && isLocalVariable(resultParent));
  }

  private static boolean isLocalVariable(@Nullable PsiElement parent) {
    return PsiTreeUtil.getNonStrictParentOfType(parent, JSFunction.class) != null;
  }
}
