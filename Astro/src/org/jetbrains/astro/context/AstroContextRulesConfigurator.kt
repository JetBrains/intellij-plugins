// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.astro.context

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContextRulesProvider
import com.intellij.polySymbols.framework.PolySymbolFramework.Companion.KIND_FRAMEWORK
import com.intellij.polySymbols.query.PolySymbolQueryConfigurator
import org.jetbrains.astro.AstroFramework

/**
 * Gives the context rules of the Astro framework and of an Astro project.
 */
internal class AstroContextRulesConfigurator : PolySymbolQueryConfigurator {
  override fun getContextRulesProviders(project: Project, dir: VirtualFile): List<PolyContextRulesProvider> =
    listOf(ASTRO_CONTEXT_RULES)
}

private val ASTRO_CONTEXT_RULES: PolyContextRulesProvider = PolyContextRulesProvider.create {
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
  }
}
