// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.blocks

import com.intellij.model.Pointer
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.query.PolySymbolScope

/**
 * The definition of a parameter of an Angular block, of the kind [org.angular2.web.NG_BLOCK_PARAMETERS].
 *
 * The parameter properties come from the [PROP_UNIQUE] and [PROP_NO_CONTENT] properties.
 * As a scope, the `on` parameter of `@defer` gives the `@defer` triggers.
 */
interface Angular2BlockParameterSymbol : PolySymbol, PolySymbolScope {

  val isUnique: Boolean
    get() = this[PROP_UNIQUE] == true

  val isPrimaryExpression: Boolean
    get() = name == PRIMARY_EXPRESSION

  val hasContent: Boolean
    get() = this[PROP_NO_CONTENT] != true

  /** The triggers of the `on` parameter of `@defer`, of the kind [org.angular2.web.NG_DEFER_ON_TRIGGERS]. */
  val triggers: List<PolySymbol>

  override fun createPointer(): Pointer<out Angular2BlockParameterSymbol>

  companion object {
    const val PRIMARY_EXPRESSION: String = "\$primary-expression"
  }

}
