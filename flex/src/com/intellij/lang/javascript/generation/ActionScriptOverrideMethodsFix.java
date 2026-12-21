// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.ide.fileTemplates.FileTemplate;
import com.intellij.ide.fileTemplates.FileTemplateManager;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.formatter.JSCodeStyleSettings;
import com.intellij.lang.javascript.index.JSSymbolUtil;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSParameterList;
import com.intellij.lang.javascript.psi.JSParameterListElement;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSReturnStatement;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.ecma6.JSTypeDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSTypeParser;
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory;
import com.intellij.lang.javascript.psi.types.primitives.JSVoidType;
import com.intellij.lang.javascript.refactoring.util.JSRefactoringUtil;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateMembersUtil;
import com.intellij.lang.javascript.validation.fixes.JSAttributeListWrapper;
import com.intellij.lang.javascript.validation.fixes.TypeScriptImplementMemberUtil;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Ref;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.containers.ContainerUtil;
import com.intellij.util.containers.MultiMap;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Properties;

/**
 * Overrides the methods of the superclasses in an ActionScript class.
 */
public class ActionScriptOverrideMethodsFix extends OverrideMethodsFix {
  private static final String ourOverriddenMethodBodyTemplate = "JavaScript Overridden Method Body.js";

  public ActionScriptOverrideMethodsFix(JSClass jsClass) {
    super(jsClass);
  }

  @Override
  protected String buildFunctionBodyText(String retType, JSParameterList parameterList, JSQualifiedNamedElement func) {
    if (!(func instanceof JSFunction)) return JSCodeStyleSettings.getSemicolon(func);
    return buildDelegatingText(retType, parameterList, (JSFunction)func, "super", anchor != null ? anchor : myJsClass);
  }

  /**
   * The ActionScript version of {@link OverrideMethodsFix#buildDelegatingText}.
   * It qualifies the call with the namespace of the function.
   */
  public static String buildDelegatingText(String retType,
                                           JSParameterList parameterList,
                                           JSFunction func,
                                           String qualifier,
                                           @NotNull PsiElement anchor) {
    @NonNls StringBuilder functionText = new StringBuilder();
    functionText.append("{\n");

    JSAttributeList attributeList = func.getAttributeList();
    if (attributeList != null && attributeList.hasModifier(JSAttributeList.ModifierType.ABSTRACT)) {
      JSType type = retType == null ? null : new JSTypeParser(anchor.getProject(), retType, JSTypeSourceFactory.createTypeSource(anchor))
        .parse();
      TypeScriptImplementMemberUtil.appendDefaultMethodBody(anchor, type, functionText, func.getName());
    }
    else {
      boolean isNoReturn = !func.isGetProperty() && noReturnStatement(retType, func) || func.isSetProperty();
      String superCall = buildSuperCall(parameterList, func, qualifier, anchor, attributeList);

      FileTemplateManager fileTemplateManager = FileTemplateManager.getInstance(anchor.getProject());
      FileTemplate template = fileTemplateManager.getCodeTemplate(ourOverriddenMethodBodyTemplate);
      Properties properties = fileTemplateManager.getDefaultProperties();
      JSType returnType =
        retType == null ? null : new JSTypeParser(anchor.getProject(), retType, JSTypeSourceFactory.createTypeSource(anchor)).parse();
      properties.setProperty(FileTemplate.ATTRIBUTE_RETURN_TYPE, retType == null ? "any" : retType);
      properties.setProperty(FileTemplate.ATTRIBUTE_DEFAULT_RETURN_VALUE, JSRefactoringUtil.defaultValueOfType(returnType));
      properties.setProperty(FileTemplate.ATTRIBUTE_CALL_SUPER, isNoReturn ? superCall : "return " + superCall);
      properties.setProperty(FileTemplate.ATTRIBUTE_PLAIN_CALL_SUPER, superCall);
      functionText.append(TypeScriptImplementMemberUtil.getBodyTextFromTemplate(template, properties));
    }

    functionText.append("}");
    return functionText.toString();
  }

  private static boolean noReturnStatement(@Nullable String retType, @NotNull JSFunction func) {
    if ("void".equals(retType)) return true;
    if (!PsiTreeUtil.findChildrenOfType(func, JSReturnStatement.class).isEmpty()) return false;
    PsiElement typeElement = func.getReturnTypeElement();
    if (typeElement != null) {
      if (typeElement instanceof JSTypeDeclaration) {
        return ((JSTypeDeclaration)typeElement).getJSType() instanceof JSVoidType;
      }
      return false;
    }
    if (func.isGetProperty()) return false;

    JSAttributeList attributeList = func.getAttributeList();
    return attributeList == null || !ContainerUtil.exists(attributeList.getChildren(), e -> e instanceof JSReferenceExpression);
  }

  private static String buildSuperCall(JSParameterList parameterList,
                                       JSFunction func,
                                       String qualifier,
                                       @NotNull PsiElement anchor,
                                       @Nullable JSAttributeList attributeList) {
    StringBuilder superBuilder = new StringBuilder();

    superBuilder.append(" ").append(qualifier);
    String name = func.getName();
    assert name != null;

    boolean indexer = false;
    if (name.startsWith(JSCommonTypeNames.SYMBOL_NAME_PREFIX)) {
      // symbol names already have indexer brackets after expanding, do nothing
    }
    else if (!JSSymbolUtil.isValidPropertyName(name)) {
      superBuilder.append("[");
      indexer = true;
    }
    else {
      superBuilder.append(".");
    }

    if (attributeList != null && ActionScriptPsiImplUtil.getNamespace(attributeList) != null) {
      superBuilder.append(ActionScriptBaseCreateMembersFix.calcNamespaceId(attributeList, ActionScriptPsiImplUtil.getNamespaceValue(attributeList), anchor))
        .append("::");
    }

    superBuilder.append(JSSymbolUtil.quoteIfSpecialPropertyName(name, false, JSCodeStyleSettings.getQuoteChar(func)));
    if (indexer) {
      superBuilder.append("]");
    }

    if (func.isGetProperty()) {
      // do nothing
    }
    else if (func.isSetProperty()) {
      superBuilder.append("=").append(parameterList.getParameters()[0].getName());
    }
    else {
      superBuilder.append("(");
      boolean first = true;
      for (JSParameterListElement param : parameterList.getParameters()) {
        if (!first) superBuilder.append(",");
        first = false;
        superBuilder.append(param.getName());
      }
      superBuilder.append(")");
    }

    return superBuilder.toString();
  }

  @Override
  protected void adjustAttributeList(JSAttributeListWrapper attributeListWrapper, JSQualifiedNamedElement qElement) {
    super.adjustAttributeList(attributeListWrapper, qElement);
    attributeListWrapper.overrideModifier(JSAttributeList.ModifierType.DYNAMIC, false);

    PsiElement element = ActionScriptResolveUtil.findParent(qElement);
    attributeListWrapper.overrideModifier(JSAttributeList.ModifierType.OVERRIDE,
                                          element instanceof JSClass && !JSResolveUtil.isObjectClass((JSClass)element));
  }

  @Override
  protected void evalAnchor(@Nullable Editor editor, PsiFile file) {
    anchor = ActionScriptCreateMembersUtil.evalAnchor(myJsClass, editor, file);
  }

  @Override
  public PsiElement doAddOneMethod(Project project, String functionText, PsiElement anchor) throws IncorrectOperationException {
    assert myJsClass != null;
    return ActionScriptCreateMembersUtil.addOneMethodToClass(myJsClass, project, functionText, anchor);
  }

  @Override
  protected String getAttributeListText(JSQualifiedNamedElement fun, @Nullable MultiMap<String, String> types) {
    Ref<PsiElement> anchorRef = Ref.create(anchor);
    String result = ActionScriptCreateMembersUtil.getAttributeListText(fun, types, myJsClass, anchorRef,
                                                                       wrapper -> adjustAttributeList(wrapper, fun));
    anchor = anchorRef.get();
    return result;
  }

  @Override
  protected @Nullable String getTypeString(JSType type, JSQualifiedNamedElement fun, @Nullable MultiMap<String, String> types) {
    Ref<PsiElement> anchorRef = Ref.create(anchor);
    String result = ActionScriptCreateMembersUtil.getTypeString(type, fun, types, myJsClass, anchorRef);
    anchor = anchorRef.get();
    return result;
  }
}
