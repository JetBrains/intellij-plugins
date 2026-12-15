// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.web

import com.intellij.AbstractBundle
import com.intellij.DynamicBundle
import org.jetbrains.annotations.NonNls

/**
 * The descriptions of the static Vue symbols, in the Markdown syntax.
 */
internal object VueSymbolsDocBundle {
  const val BUNDLE: @NonNls String = "messages.VueSymbolsDocBundle"

  /** The bundle, which the libraries of the static Vue symbols use. */
  val bundle: AbstractBundle = DynamicBundle(VueSymbolsDocBundle::class.java, BUNDLE)
}
