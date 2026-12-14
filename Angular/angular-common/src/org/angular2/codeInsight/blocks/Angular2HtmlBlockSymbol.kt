// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.blocks

import com.intellij.model.Pointer
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.query.PolySymbolScope

/**
 * The definition of an Angular block, such as `@if` or `@defer`, of the kind [org.angular2.web.NG_BLOCKS].
 *
 * The block properties come from the [PROP_IS_PRIMARY], [PROP_PRIMARY_BLOCK], [PROP_UNIQUE], [PROP_ORDER]
 * and [PROP_NESTED_SECONDARY_BLOCKS] properties.
 * As a scope, the block gives its parameters, its parameter prefixes and its implicit variables.
 */
interface Angular2HtmlBlockSymbol : PolySymbol, PolySymbolScope {

  val isPrimary: Boolean
    get() = this[PROP_IS_PRIMARY] == true

  val primaryBlock: String?
    get() = this[PROP_PRIMARY_BLOCK]

  val isUnique: Boolean
    get() = this[PROP_UNIQUE] == true

  val last: Boolean
    get() = this[PROP_ORDER] == "last"

  val preferredLast: Boolean
    get() = this[PROP_ORDER] == "preferred-last"

  val hasNestedSecondaryBlocks: Boolean
    get() = this[PROP_NESTED_SECONDARY_BLOCKS] == true

  val parameters: List<Angular2BlockParameterSymbol>

  val parameterPrefixes: List<Angular2BlockParameterPrefixSymbol>

  /** The JS symbols that the block declares in its contents, such as `$index` of `@for`. */
  val implicitVariables: List<PolySymbol>

  override fun createPointer(): Pointer<out Angular2HtmlBlockSymbol>

}
