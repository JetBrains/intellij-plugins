package com.intellij.lang.javascript.refactoring.extractMethod.signatureGenerator;

import com.intellij.lang.javascript.DialectOptionHolder;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.refactoring.JSVisibilityUtil;
import com.intellij.openapi.util.Couple;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.util.text.Strings;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

public class ECMA4FunctionSignatureGenerator extends JSFunctionSignatureGenerator {

  @Override
  protected void appendFunctionNameWithModifiers(JSFunctionSignatureInfo info, StringBuilder result, PsiElement context) {
    if (info.getScope() == JSFunctionSignatureInfo.Scope.CLASS) {
      JSAttributeList.AccessType type = info.getAccessType();
      result.append(JSVisibilityUtil.accessTypeToKeyword(type, DialectOptionHolder.ECMA_4)).append(" ");
    }
    if (info.isStatic()) {
      result.append("static ");
    }
    result.append("function ").append(info.getFunctionName());
  }


  @Override
  protected @NotNull String getFunctionParameter(Couple<String> parameterWithType) {
    if (Strings.areSameInstance(parameterWithType.second, JSFunctionSignatureInfo.VAR_ARG_TYPE)) {
      return "... " + parameterWithType.first;
    }

    String type = parameterWithType.second;
    return parameterWithType.first + ":" + (StringUtil.isEmpty(type) ? "*" : type);
  }

  @Override
  protected void appendFunctionEnding(JSFunctionSignatureInfo info, StringBuilder result) {
    result.append(":");
    result.append(info.getReturnType());
  }
}
