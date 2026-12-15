// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.libraries.nuxt

import com.intellij.lang.javascript.frameworks.JSXmlAttributePathUtil.ROOT_DIRECTORIES_KIND
import com.intellij.polySymbols.query.PolySymbolQueryScopeContributor
import com.intellij.polySymbols.query.PolySymbolQueryScopeProviderRegistrar
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.polySymbols.query.polySymbolScope
import org.jetbrains.vuejs.libraries.KIND_VUE_SSR_FRAMEWORK
import org.jetbrains.vuejs.libraries.VUE_FRAMEWORK_NUXT

/**
 * Contributes the route directory of Nuxt in a Nuxt project.
 */
internal class NuxtRootDirectoriesScopeContributor : PolySymbolQueryScopeContributor {
  override fun registerProviders(registrar: PolySymbolQueryScopeProviderRegistrar) {
    registrar
      .forAnywhere()
      .inContext { it[KIND_VUE_SSR_FRAMEWORK] == VUE_FRAMEWORK_NUXT }
      .contributeScopeProvider { _, _ -> NUXT_ROOT_DIRECTORIES }
  }
}

private val NUXT_ROOT_DIRECTORIES: List<PolySymbolScope> = listOf(polySymbolScope {
  provides(ROOT_DIRECTORIES_KIND)
  requiresResolve(false)
  initialize {
    addSymbol(ROOT_DIRECTORIES_KIND, "pages")
  }
})
