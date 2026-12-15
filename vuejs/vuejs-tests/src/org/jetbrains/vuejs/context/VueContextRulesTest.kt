// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.context

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.PolyContextKind
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.framework.PolySymbolFramework.Companion.KIND_FRAMEWORK
import com.intellij.psi.PsiManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.vuejs.libraries.KIND_VUE_CLASS_COMPONENT_LIBRARY
import org.jetbrains.vuejs.libraries.KIND_VUE_SSR_FRAMEWORK
import org.jetbrains.vuejs.libraries.KIND_VUE_STORE
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Checks the static context rules of the Vue framework and of the Vue libraries.
 */
@TestApplication
class VueContextRulesTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @Test
  fun `vue enables the Vue framework`(): Unit =
    doTest(SCRIPT, "vue", KIND_FRAMEWORK, "vue")

  @Test
  fun `the Vue CLI enables the Vue framework`(): Unit =
    doTest(SCRIPT, "@vue/cli", KIND_FRAMEWORK, "vue")

  @Test
  fun `a Vue file enables the Vue framework`(): Unit =
    doTest("src/App.vue", null, KIND_FRAMEWORK, "vue")

  @Test
  fun `a script without Vue has no framework`(): Unit =
    doTest(SCRIPT, null, KIND_FRAMEWORK, null)

  @Test
  fun `vuex enables the Vuex store`(): Unit =
    doTest(SCRIPT, "vuex", KIND_VUE_STORE, "vuex")

  @Test
  fun `pinia enables the Pinia store`(): Unit =
    doTest(SCRIPT, "pinia", KIND_VUE_STORE, "pinia")

  @Test
  fun `nuxt enables the Nuxt SSR framework`(): Unit =
    doTest(SCRIPT, "nuxt", KIND_VUE_SSR_FRAMEWORK, "nuxt")

  @Test
  fun `vue-class-component enables its class component library`(): Unit =
    doTest(SCRIPT, "vue-class-component", KIND_VUE_CLASS_COMPONENT_LIBRARY, "vue-class-component")

  @Test
  fun `vue-property-decorator enables its class component library`(): Unit =
    doTest(SCRIPT, "vue-property-decorator", KIND_VUE_CLASS_COMPONENT_LIBRARY, "vue-property-decorator")

  @Test
  fun `vue-facing-decorator enables its class component library`(): Unit =
    doTest(SCRIPT, "vue-facing-decorator", KIND_VUE_CLASS_COMPONENT_LIBRARY, "vue-facing-decorator")

  private fun doTest(path: String, dependency: String?, kind: PolyContextKind, expected: String?): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("package.json", if (dependency == null) "{}" else """{ "dependencies": { "$dependency": "1.0.0" } }""")
    myFixture.addFileToProject(path, "")
    withContext(Dispatchers.EDT) {
      UIUtil.dispatchAllInvocationEvents()
    }
    val file = myFixture.tempDirFixture.getFile(path)!!
    val actual = readAction {
      PolyContext.get(kind, PsiManager.getInstance(myFixture.project).findFile(file)!!)
    }
    assertEquals(expected, actual)
  }

  private companion object {
    const val SCRIPT = "src/main.js"
  }
}
