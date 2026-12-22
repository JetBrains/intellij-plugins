// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.formatter.JSCodeStyleSettings;
import com.intellij.lang.javascript.formatter.JSFormatterUtil;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.util.JSClassUtils;
import com.intellij.lang.javascript.validation.JSConstructorChecker;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateMembersFix;
import com.intellij.lang.javascript.validation.fixes.BaseCreateMembersFix;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Generates the constructor of an ActionScript class.
 * For the other dialects, it does the same as {@link JavaScriptGenerateConstructorHandler}.
 */
public class ActionScriptGenerateConstructorHandler extends JavaScriptGenerateConstructorHandler {
  @Override
  protected BaseCreateMembersFix createFix(PsiElement jsClass) {
    if (!ActionScriptDialectDetector.isActionScript(jsClass)) return super.createFix(jsClass);

    return new ActionScriptCreateMembersFix<>(jsClass) {
      @Override
      public void invoke(@NotNull Project project, Editor editor, PsiFile file) throws IncorrectOperationException {
        Set<JSVariable> variables = new LinkedHashSet<>();
        for (JSElement element : getElementsToProcess()) {
          if (element instanceof JSVariable) variables.add((JSVariable)element);
        }
        evalAnchor(editor, file);
        doAddOneMethod(project, createConstructorText((JSClass)jsClass, variables), anchor);
      }

      @Override
      public Set<JSElement> getElementsToProcess() {
        Set<JSElement> result = new LinkedHashSet<>();
        JSFunction superConstructor = JSConstructorChecker.getNontrivialSuperClassConstructor((JSClass)jsClass);
        if (superConstructor != null) {
          Collections.addAll(result, superConstructor.getParameterVariables());
        }
        result.addAll(super.getElementsToProcess());
        return result;
      }
    };
  }

  private static @NotNull String createConstructorText(@NotNull JSClass jsClass, @NotNull Set<JSVariable> variables) {
    StringBuilder functionText = new StringBuilder("public function ").append(jsClass.getName()).append('(');
    StringBuilder initialization = new StringBuilder();
    String semicolon = JSCodeStyleSettings.getSemicolon(jsClass);
    boolean first = true;
    boolean inSuperCall = false;
    Set<String> names = new HashSet<>();

    for (JSVariable var : variables) {
      String name = var.getName();
      if (name == null) continue;
      boolean isDuplicateName = !names.add(name);

      if (!first && !isDuplicateName) {
        functionText.append(", ");
      }
      first = false;

      String parameterName = JSFormatterUtil.transformVarNameToAccessorName(name, jsClass);
      String typeString = BaseCreateMembersFix.getProcessedType(var.getJSType(), jsClass, var);
      if (!isDuplicateName) {
        functionText.append(parameterName);
        if (typeString != null) {
          functionText.append(':').append(typeString);
        }
      }

      if (ActionScriptResolveUtil.findParent(var) == jsClass) {
        if (inSuperCall) {
          initialization.append(')').append(semicolon).append('\n');
          inSuperCall = false;
        }
        if (parameterName.equals(name)) {
          initialization.append("this.");
        }
        else {
          String qualifier = JSClassUtils.getDefaultFieldQualifier(jsClass, true);
          if (qualifier != null) initialization.append(qualifier);
        }
        initialization.append(name).append(" = ").append(parameterName).append(semicolon).append('\n');
      }
      else {
        initialization.append(inSuperCall ? ", " : "super(").append(parameterName);
        inSuperCall = true;
      }
    }

    if (inSuperCall) {
      initialization.append(')').append(semicolon).append('\n');
    }
    functionText.append(") {\n").append(initialization).append('}');
    return functionText.toString();
  }
}
