// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.frameworks.nextjs

import com.intellij.polySymbols.context.StaticPolyContextRulesProvider

/**
 * Gives the context rules of a Next.js project.
 */
internal class NextJsContextRulesProvider : StaticPolyContextRulesProvider({
  contextKind(NEXTJS_PROJECT_CONTEXT_KIND) {
    contextName("true") {
      enabledWhen {
        pkgManagerDependencies("node-packages", listOf("next"))
        ideLibraries(listOf("next"))
      }
    }
    // `isNextJsProject` also accepts this name from a `.jb-context` file.
    contextName("nextjs") {}
  }
})
