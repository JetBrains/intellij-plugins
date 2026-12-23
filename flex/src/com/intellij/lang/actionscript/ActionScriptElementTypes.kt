package com.intellij.lang.actionscript

import com.intellij.lang.actionscript.psi.impl.ActionScriptFunctionImpl
import com.intellij.lang.actionscript.types.ActionScriptFunctionElementType
import com.intellij.lang.actionscript.types.ActionScriptFunctionExpressionElementType
import com.intellij.lang.actionscript.types.ActionScriptParameterElementType
import com.intellij.lang.actionscript.types.ActionScriptVariableElementType
import com.intellij.lang.javascript.JSCompositeElementType
import com.intellij.lang.javascript.psi.JSElementType
import com.intellij.lang.javascript.psi.JSFunctionExpression
import com.intellij.lang.javascript.psi.JSParameter
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement
import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement
import com.intellij.lang.javascript.psi.ecmal4.JSUseNamespaceDirective
import com.intellij.lang.javascript.psi.ecmal4.impl.JSConditionalCompileVariableReferenceImpl
import com.intellij.lang.javascript.psi.ecmal4.impl.JSGenericSignatureImpl
import com.intellij.lang.javascript.types.ActionScriptAttributeListElementType
import com.intellij.lang.javascript.types.ActionScriptBlockStatementElementType
import com.intellij.lang.javascript.types.ActionScriptClassElementType
import com.intellij.lang.javascript.types.JSAttributeElementType
import com.intellij.lang.javascript.types.JSAttributeListElementType
import com.intellij.lang.javascript.types.JSAttributeNameValuePairType
import com.intellij.lang.javascript.types.JSImportStatementElementType
import com.intellij.lang.javascript.types.JSIncludeDirectiveElementType
import com.intellij.lang.javascript.types.JSNamespaceDeclarationElementType
import com.intellij.lang.javascript.types.JSPackageStatementElementType
import com.intellij.lang.javascript.types.JSUseNamespaceDirectiveType
import com.intellij.psi.tree.IElementType

object ActionScriptElementTypes {
  @JvmField
  val ACTIONSCRIPT_VARIABLE: ActionScriptVariableElementType =
    ActionScriptVariableElementType()

  @JvmField
  val ACTIONSCRIPT_FUNCTION: JSElementType<ActionScriptFunctionImpl> =
    ActionScriptFunctionElementType()

  @JvmField
  val ACTIONSCRIPT_FUNCTION_EXPRESSION: JSElementType<JSFunctionExpression> =
    ActionScriptFunctionExpressionElementType()

  @JvmField
  val USE_NAMESPACE_DIRECTIVE: JSElementType<JSUseNamespaceDirective> =
    JSUseNamespaceDirectiveType()

  @JvmField
  val INCLUDE_DIRECTIVE: JSElementType<JSIncludeDirective> =
    JSIncludeDirectiveElementType()

  @JvmField
  val NAMESPACE_DECLARATION: JSElementType<JSNamespaceDeclaration> =
    JSNamespaceDeclarationElementType()

  @JvmField
  val ACTIONSCRIPT_PARAMETER: JSElementType<JSParameter> =
    ActionScriptParameterElementType()

  @JvmField
  val ACTIONSCRIPT_ATTRIBUTE_LIST: JSAttributeListElementType =
    ActionScriptAttributeListElementType()

  @JvmField
  val ATTRIBUTE: JSElementType<JSAttribute> =
    JSAttributeElementType()

  @JvmField
  val ATTRIBUTE_NAME_VALUE_PAIR: JSElementType<JSAttributeNameValuePair> =
    JSAttributeNameValuePairType()

  @JvmField
  val ACTIONSCRIPT_CLASS: ActionScriptClassElementType =
    ActionScriptClassElementType()

  @JvmField
  val BLOCK_STATEMENT: IElementType =
    ActionScriptBlockStatementElementType()

  @JvmField
  val PACKAGE_STATEMENT: JSElementType<JSPackageStatement> =
    JSPackageStatementElementType()

  @JvmField
  val IMPORT_STATEMENT: JSElementType<JSImportStatement> =
    JSImportStatementElementType()

  @JvmField
  val GENERIC_SIGNATURE: IElementType =
    JSCompositeElementType.build("GENERIC_SIGNATURE") { JSGenericSignatureImpl(it) }

  @JvmField
  val CONDITIONAL_COMPILE_VARIABLE_REFERENCE: IElementType =
    JSCompositeElementType.build("CONDITIONAL_COMPILE_VARIABLE_REFERENCE") { JSConditionalCompileVariableReferenceImpl(it) }
}
