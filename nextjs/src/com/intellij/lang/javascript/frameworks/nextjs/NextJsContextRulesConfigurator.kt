// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.frameworks.nextjs

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContextRulesProvider
import com.intellij.polySymbols.query.PolySymbolQueryConfigurator

/**
 * Gives the context rules of a Next.js project.
 */
internal class NextJsContextRulesConfigurator : PolySymbolQueryConfigurator {
  override fun getContextRulesProviders(project: Project, dir: VirtualFile): List<PolyContextRulesProvider> =
    listOf(NEXTJS_CONTEXT_RULES)
}

private val NEXTJS_CONTEXT_RULES: PolyContextRulesProvider = PolyContextRulesProvider.create {
  contextKind(NEXTJS_PROJECT_CONTEXT_KIND) {
    contextName("true") {
      enabledWhen {
        pkgManagerDependencies("node-packages", listOf("next"))
        ideLibraries(listOf("next"))
      }
    }
  }
}
