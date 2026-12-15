// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.libraries

import com.intellij.polySymbols.context.PolyContextRulesProvider

/**
 * The context rules of the store, SSR framework and class component libraries of Vue.
 */
internal val VUE_LIBRARY_CONTEXT_RULES: PolyContextRulesProvider = PolyContextRulesProvider.create {
  contextKind(KIND_VUE_STORE) {
    contextName(VUE_STORE_VUEX) {
      enabledWhen {
        pkgManagerDependencies("node-packages", listOf("vuex"))
        ideLibraries(listOf("vuex"))
      }
    }
    contextName(VUE_STORE_PINIA) {
      enabledWhen { pkgManagerDependencies("node-packages", listOf("pinia")) }
    }
  }
  contextKind(KIND_VUE_SSR_FRAMEWORK) {
    contextName(VUE_FRAMEWORK_NUXT) {
      enabledWhen { pkgManagerDependencies("node-packages", listOf("nuxt")) }
    }
  }
  contextKind(KIND_VUE_CLASS_COMPONENT_LIBRARY) {
    contextName(VUE_CLASS_COMPONENT) {
      enabledWhen { pkgManagerDependencies("node-packages", listOf("vue-class-component")) }
    }
    contextName("vue-property-decorator") {
      enabledWhen { pkgManagerDependencies("node-packages", listOf("vue-property-decorator")) }
    }
    contextName("vue-facing-decorator") {
      enabledWhen { pkgManagerDependencies("node-packages", listOf("vue-facing-decorator")) }
    }
  }
}
