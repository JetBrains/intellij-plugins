// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.context

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContextRulesProvider
import com.intellij.polySymbols.framework.PolySymbolFramework.Companion.KIND_FRAMEWORK
import com.intellij.polySymbols.query.PolySymbolQueryConfigurator

/**
 * Gives the context rules of the Vue framework.
 */
internal class VueFrameworkContextRulesConfigurator : PolySymbolQueryConfigurator {
  override fun getContextRulesProviders(project: Project, dir: VirtualFile): List<PolyContextRulesProvider> =
    listOf(VUE_FRAMEWORK_CONTEXT_RULES)
}

private val VUE_FRAMEWORK_CONTEXT_RULES: PolyContextRulesProvider = PolyContextRulesProvider.create {
  contextKind(KIND_FRAMEWORK) {
    contextName("vue") {
      enabledWhen {
        pkgManagerDependencies("node-packages", listOf("vue", "@vue/cli"))
        fileExtensions(listOf("vue"))
        ideLibraries(listOf("vue"))
      }
    }
  }
}
