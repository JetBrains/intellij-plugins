// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript

import com.intellij.extapi.psi.StubBasedPsiElementBase
import com.intellij.lang.javascript.JSElementTypes
import com.intellij.lang.javascript.JSElementTypesImpl
import com.intellij.lang.javascript.JSExtendedLanguagesTokenSetProvider
import com.intellij.lang.javascript.JSTokenTypes
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList
import com.intellij.lang.javascript.psi.impl.JSVarStatementBase
import com.intellij.lang.javascript.psi.util.JSStubBasedPsiTreeUtil
import com.intellij.psi.tree.TokenSet

/**
 * The JavaScript token sets with the ActionScript element types added.
 */
object ActionScriptTokenSets {
  @JvmField
  val FUNCTION_DECLARATIONS: TokenSet = JSExtendedLanguagesTokenSetProvider.FUNCTION_DECLARATIONS

  @JvmField
  val FUNCTION_EXPRESSIONS: TokenSet = JSExtendedLanguagesTokenSetProvider.FUNCTION_EXPRESSIONS

  @JvmField
  val FUNCTIONS: TokenSet = JSExtendedLanguagesTokenSetProvider.FUNCTIONS

  @JvmField
  val ATTRIBUTE_LISTS: TokenSet = TokenSet.orSet(
    JSElementTypesImpl.ATTRIBUTE_LISTS,
    TokenSet.create(ActionScriptElementTypes.ACTIONSCRIPT_ATTRIBUTE_LIST),
  )

  @JvmField
  val STATEMENTS: TokenSet = TokenSet.orSet(
    JSExtendedLanguagesTokenSetProvider.STATEMENTS,
    TokenSet.create(
      ActionScriptElementTypes.IMPORT_STATEMENT,
      ActionScriptElementTypes.PACKAGE_STATEMENT,
      ActionScriptElementTypes.USE_NAMESPACE_DIRECTIVE,
    ),
  )

  @JvmField
  val SOURCE_ELEMENTS: TokenSet = TokenSet.orSet(
    JSExtendedLanguagesTokenSetProvider.SOURCE_ELEMENTS,
    STATEMENTS,
    FUNCTION_DECLARATIONS,
    TokenSet.create(
      ActionScriptElementTypes.NAMESPACE_DECLARATION,
      ActionScriptElementTypes.INCLUDE_DIRECTIVE,
      ActionScriptElementTypes.USE_NAMESPACE_DIRECTIVE,
    ),
  )

  @JvmField
  val OUR_STUBBED_FILTER: TokenSet = TokenSet.orSet(
    JSExtendedLanguagesTokenSetProvider.OUR_STUBBED_FILTER,
    TokenSet.create(
      ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION,
      ActionScriptElementTypes.ACTIONSCRIPT_ATTRIBUTE_LIST,
      ActionScriptElementTypes.ATTRIBUTE,
      ActionScriptElementTypes.INCLUDE_DIRECTIVE,
      ActionScriptElementTypes.PACKAGE_STATEMENT,
    ),
  )

  private val ATTRIBUTE_LIST_STOP_AT: TokenSet = TokenSet.orSet(SOURCE_ELEMENTS, TokenSet.create(JSTokenTypes.LBRACE))

  private val AFTER_VAR_ATTRIBUTE_LIST: TokenSet =
    TokenSet.orSet(JSTokenTypes.VAR_MODIFIERS, JSExtendedLanguagesTokenSetProvider.VARIABLES)

  /**
   * Returns the ActionScript variant of a JavaScript token set, or the token set itself.
   */
  @JvmStatic
  fun withActionScriptTypes(set: TokenSet): TokenSet = when {
    set === JSExtendedLanguagesTokenSetProvider.SOURCE_ELEMENTS -> SOURCE_ELEMENTS
    set === JSExtendedLanguagesTokenSetProvider.STATEMENTS -> STATEMENTS
    set === JSExtendedLanguagesTokenSetProvider.OUR_STUBBED_FILTER -> OUR_STUBBED_FILTER
    set === JSElementTypes.FUNCTION_DECLARATIONS -> FUNCTION_DECLARATIONS
    set === JSElementTypes.FUNCTION_EXPRESSIONS -> FUNCTION_EXPRESSIONS
    set === JSElementTypes.FUNCTIONS -> FUNCTIONS
    set === JSElementTypesImpl.ATTRIBUTE_LISTS -> ATTRIBUTE_LISTS
    else -> set
  }

  @JvmStatic
  fun getAttributeList(element: StubBasedPsiElementBase<*>): JSAttributeList? {
    return JSStubBasedPsiTreeUtil.getStubOrPsiChild(element, ATTRIBUTE_LISTS, ATTRIBUTE_LIST_STOP_AT) as JSAttributeList?
  }

  @JvmStatic
  fun getVarStatementAttributeList(statement: JSVarStatementBase): JSAttributeList? {
    return JSStubBasedPsiTreeUtil.getStubOrPsiChild(statement, ATTRIBUTE_LISTS, AFTER_VAR_ATTRIBUTE_LIST) as JSAttributeList?
  }
}
