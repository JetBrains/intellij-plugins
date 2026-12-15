// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.AbstractBundle
import com.intellij.DynamicBundle
import org.jetbrains.annotations.Nls
import org.jetbrains.annotations.NonNls
import org.jetbrains.annotations.PropertyKey

/**
 * The descriptions of the static Angular symbols, in the Markdown syntax.
 */
internal object Angular2SymbolsDocBundle {
  const val BUNDLE: @NonNls String = "messages.Angular2SymbolsDocBundle"
  private val instance = DynamicBundle(Angular2SymbolsDocBundle::class.java, BUNDLE)

  /** The bundle, which the libraries of the static Angular symbols use. */
  val bundle: AbstractBundle
    get() = instance

  @JvmStatic
  fun message(key: @PropertyKey(resourceBundle = BUNDLE) String): @Nls String =
    instance.getMessage(key)
}
