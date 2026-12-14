// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.blocks

import com.intellij.model.Pointer
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.query.PolySymbolScope

/**
 * The definition of a parameter prefix of an Angular block, such as `prefetch` of `@defer`,
 * of the kind [org.angular2.web.NG_BLOCK_PARAMETER_PREFIXES].
 */
interface Angular2BlockParameterPrefixSymbol : PolySymbol, PolySymbolScope {

  /** The parameters that are available only after the prefix. */
  val parameters: List<Angular2BlockParameterSymbol>

  override fun createPointer(): Pointer<out Angular2BlockParameterPrefixSymbol>

}
