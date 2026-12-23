// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.astro.context

import com.intellij.polySymbols.context.StaticPolyContextRulesProvider
import com.intellij.polySymbols.framework.PolySymbolFramework.Companion.KIND_FRAMEWORK
import org.jetbrains.astro.AstroFramework

/**
 * Gives the context rules of the Astro framework and of an Astro project.
 */
internal class AstroContextRulesProvider : StaticPolyContextRulesProvider({
  contextKind(KIND_FRAMEWORK) {
    contextName(AstroFramework.ID) {
      enabledWhen {
        pkgManagerDependencies("node-packages", listOf("astro"))
        ideLibraries(listOf("astro"))
        fileExtensions(listOf("astro"))
      }
    }
  }
  contextKind(KIND_ASTRO_PROJECT) {
    contextName("true") {
      enabledWhen {
        pkgManagerDependencies("node-packages", listOf("astro"))
        fileExtensions(listOf("astro"))
      }
    }
    // `isAstroProject` also accepts this name from a `.jb-context` file.
    contextName("astro") {}
  }
})
