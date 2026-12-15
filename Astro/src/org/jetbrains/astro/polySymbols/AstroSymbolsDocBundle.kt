// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.astro.polySymbols

import com.intellij.AbstractBundle
import com.intellij.DynamicBundle
import org.jetbrains.annotations.NonNls

/**
 * The descriptions of the static Astro symbols, in the Markdown syntax.
 */
internal object AstroSymbolsDocBundle {
  const val BUNDLE: @NonNls String = "messages.AstroSymbolsDocBundle"

  /** The bundle, which the library of the static Astro symbols uses. */
  val bundle: AbstractBundle = DynamicBundle(AstroSymbolsDocBundle::class.java, BUNDLE)
}
