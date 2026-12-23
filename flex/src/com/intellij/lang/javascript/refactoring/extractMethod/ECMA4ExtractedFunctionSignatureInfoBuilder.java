package com.intellij.lang.javascript.refactoring.extractMethod;

import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSImportHandlingUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.refactoring.extractMethod.signatureGenerator.ECMA4FunctionSignatureGenerator;
import com.intellij.lang.javascript.refactoring.extractMethod.signatureGenerator.JSFunctionSignatureGenerator;
import com.intellij.lang.javascript.refactoring.extractMethod.signatureGenerator.JSFunctionSignatureInfo;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static com.intellij.lang.javascript.psi.JSCommonTypeNames.ANY_TYPE;

public class ECMA4ExtractedFunctionSignatureInfoBuilder extends JSExtractedFunctionSignatureInfoBuilder {
  private static final ECMA4FunctionSignatureGenerator ECMA4_GENERATOR = new ECMA4FunctionSignatureGenerator();

  @Override
  protected JSFunctionSignatureGenerator getGenerator() {
    return ECMA4_GENERATOR;
  }

  @Override
  protected void fill(JSFunctionSignatureInfo result,
                      JSExtractFunctionSettings settings,
                      JSExtractFunctionHandler.IntroductionScope introductionScope,
                      JSSignatureContext context) {
    super.fill(result, settings, introductionScope, context);

    setAccessType(result, settings);
    setReturnType(result, introductionScope, context.getContextElement());
  }

  private static void setReturnType(JSFunctionSignatureInfo result,
                                    JSExtractFunctionHandler.IntroductionScope introductionScope,
                                    PsiElement anchor) {
    String typeName = JSResolveUtil.getShortTypeName(introductionScope.returnType, true);
    if (ActionScriptResolveUtil.shortReferenceIsAmbiguousOrUnequal(typeName, anchor, introductionScope.returnType, true)) {
      typeName = introductionScope.returnType;
    }
    result.setReturnType(typeName);
  }

  @Override
  protected @Nullable String getStringType(@NotNull JSNamedElement variable, @Nullable JSExtractFunctionSettings.ParameterInfo parameterInfo) {
    String type = getStringTypeImpl(variable, parameterInfo);

    String shortenedType = getShortenedType(type, variable);

    return StringUtil.isEmpty(shortenedType) ? "*" : shortenedType;
  }

  private static String getShortenedType(@Nullable String type, final @NotNull PsiElement context) {
    if (type == null) {
      type = ANY_TYPE;
    }
    else {
      String shortName = JSResolveUtil.getShortTypeName(type, true);

      final String expr = JSImportHandlingUtil.resolveTypeName(shortName, context);
      if (expr != null && !expr.equals(shortName) &&
          !ActionScriptResolveUtil.shortReferenceIsAmbiguousOrUnequal(shortName, context, type, true)) {
        type = shortName;
      }
    }
    return type;
  }
}
