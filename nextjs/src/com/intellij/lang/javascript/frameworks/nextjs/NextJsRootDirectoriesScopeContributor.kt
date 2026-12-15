// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.frameworks.nextjs

import com.intellij.lang.javascript.frameworks.JSXmlAttributePathUtil.ROOT_DIRECTORIES_KIND
import com.intellij.polySymbols.query.PolySymbolQueryScopeContributor
import com.intellij.polySymbols.query.PolySymbolQueryScopeProviderRegistrar
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.polySymbols.query.polySymbolScope

/**
 * Contributes the route directories of Next.js in a Next.js project.
 */
internal class NextJsRootDirectoriesScopeContributor : PolySymbolQueryScopeContributor {
  override fun registerProviders(registrar: PolySymbolQueryScopeProviderRegistrar) {
    registrar
      .forAnywhere()
      .inContext { isNextJsContext(it) }
      .contributeScopeProvider { _, _ -> NEXTJS_ROOT_DIRECTORIES }
  }
}

private val NEXTJS_ROOT_DIRECTORIES: List<PolySymbolScope> = listOf(polySymbolScope {
  provides(ROOT_DIRECTORIES_KIND)
  requiresResolve(false)
  initialize {
    addSymbol(ROOT_DIRECTORIES_KIND, "app")
    addSymbol(ROOT_DIRECTORIES_KIND, "pages")
  }
})
