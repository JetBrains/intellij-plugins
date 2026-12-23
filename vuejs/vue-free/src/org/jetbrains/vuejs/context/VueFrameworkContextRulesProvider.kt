// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.context

import com.intellij.polySymbols.context.StaticPolyContextRulesProvider
import com.intellij.polySymbols.framework.PolySymbolFramework.Companion.KIND_FRAMEWORK

/**
 * Gives the context rules of the Vue framework.
 */
internal class VueFrameworkContextRulesProvider : StaticPolyContextRulesProvider({
  contextKind(KIND_FRAMEWORK) {
    contextName("vue") {
      enabledWhen {
        pkgManagerDependencies("node-packages", listOf("vue", "@vue/cli"))
        fileExtensions(listOf("vue"))
        ideLibraries(listOf("vue"))
      }
    }
  }
})
