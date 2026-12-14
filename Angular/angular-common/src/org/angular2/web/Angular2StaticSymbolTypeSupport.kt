// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.openapi.components.service
import com.intellij.polySymbols.utils.PolySymbolTypeSupport
import org.jetbrains.annotations.ApiStatus

/**
 * Gives the type support that resolves the JS types of the static Angular symbols.
 *
 * The static Angular symbols load on the frontend and on the backend, but the JS types are available only on the backend.
 * The default implementation gives no type support. The backend overrides the service.
 */
@ApiStatus.Internal
interface Angular2StaticSymbolTypeSupport {

  /** The type support, or `null` if the JS types are not available. */
  val typeSupport: PolySymbolTypeSupport?

  companion object {
    @JvmStatic
    fun getInstance(): Angular2StaticSymbolTypeSupport = service()
  }
}

internal class Angular2DefaultStaticSymbolTypeSupport : Angular2StaticSymbolTypeSupport {
  override val typeSupport: PolySymbolTypeSupport?
    get() = null
}
