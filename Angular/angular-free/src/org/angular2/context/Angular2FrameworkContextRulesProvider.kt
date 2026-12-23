// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.context

import com.intellij.polySymbols.context.StaticPolyContextRulesProvider
import com.intellij.polySymbols.framework.PolySymbolFramework.Companion.KIND_FRAMEWORK

/**
 * Gives the context rules of the Angular framework.
 */
internal class Angular2FrameworkContextRulesProvider : StaticPolyContextRulesProvider({
  contextKind(KIND_FRAMEWORK) {
    contextName("angular") {
      enabledWhen { pkgManagerDependencies("node-packages", listOf("@angular/core")) }
    }
  }
})
