// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.context

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContext
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.vuejs.libraries.componentDecorator.COMPONENT_DEC
import org.jetbrains.vuejs.libraries.componentDecorator.OPTIONS_DEC
import org.jetbrains.vuejs.libraries.nuxt.model.impl.NuxtApplicationImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Checks the Vue, `vue-class-component` and Nuxt version checks, which read the package versions from PolyContext.
 */
@TestApplication
class VuePackageVersionTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @Test
  fun `Vue 2 before 2_7 has no defineComponent`(): Unit = doTest(
    "package.json" to dependencies("vue" to "^2.6.0"),
    "node_modules/vue/package.json" to packageJson("vue", "2.6.14"),
  ) {
    assertFalse(readAction { supportsDefineComponent(component()) })
    assertTrue(readAction { isVue2(myFixture.project, componentFile) })
    assertFalse(readAction { isVue3(component()) })
  }

  @Test
  fun `a Vue 2_7 pre-release has defineComponent`(): Unit = doTest(
    "package.json" to dependencies("vue" to "^2.7.0-beta.1"),
  ) {
    assertTrue(readAction { supportsDefineComponent(component()) })
    assertTrue(readAction { isVue2(myFixture.project, componentFile) })
  }

  @Test
  fun `Vue 3 is not Vue 2`(): Unit = doTest(
    "package.json" to dependencies("vue" to "^3.4.0"),
    "node_modules/vue/package.json" to packageJson("vue", "3.4.21"),
  ) {
    assertTrue(readAction { supportsDefineComponent(component()) })
    assertFalse(readAction { isVue2(myFixture.project, componentFile) })
    assertTrue(readAction { isVue3(component()) })
  }

  @Test
  fun `the installed Vue version wins over the declared range`(): Unit = doTest(
    "package.json" to dependencies("vue" to "^2.6.0"),
    "node_modules/vue/package.json" to packageJson("vue", "3.4.21"),
  ) {
    assertFalse(readAction { isVue2(myFixture.project, componentFile) })
    assertTrue(readAction { isVue3(component()) })
  }

  @Test
  fun `an unknown Vue version counts as the newest version`(): Unit = doTest(
    "package.json" to dependencies("vue" to "latest"),
  ) {
    assertTrue(readAction { supportsDefineComponent(component()) })
    assertFalse(readAction { isVue2(myFixture.project, componentFile) })
    assertTrue(readAction { isVue3(component()) })
  }

  @Test
  fun `vue-class-component 8 uses the Options decorator`(): Unit = doTest(
    "package.json" to dependencies("vue-class-component" to "^8.0.0-rc.1"),
  ) {
    assertEquals(OPTIONS_DEC, readAction { getVueClassComponentDecoratorName(component()) })
  }

  @Test
  fun `vue-class-component 7 uses the Component decorator`(): Unit = doTest(
    "package.json" to dependencies("vue-class-component" to "^7.2.6"),
  ) {
    assertEquals(COMPONENT_DEC, readAction { getVueClassComponentDecoratorName(component()) })
  }

  @Test
  fun `the Nuxt version is the installed version`(): Unit = doTest(
    "package.json" to dependencies("nuxt" to "^3.10.0"),
    "node_modules/nuxt/package.json" to packageJson("nuxt", "3.10.1-rc.2"),
    NUXT_CONFIG to "",
  ) {
    assertEquals("3.10.1", readAction { nuxtApplication().nuxtVersion }?.rawVersion)
  }

  @Test
  fun `the Nuxt version falls back to nuxt3`(): Unit = doTest(
    "package.json" to dependencies("nuxt3" to "latest"),
    "node_modules/nuxt3/package.json" to packageJson("nuxt3", "3.0.0-rc.1"),
    NUXT_CONFIG to "",
  ) {
    assertEquals("3.0.0", readAction { nuxtApplication().nuxtVersion }?.rawVersion)
  }

  @Test
  fun `a Nuxt package that is not installed has no version`(): Unit = doTest(
    "package.json" to dependencies("nuxt" to "^3.10.0"),
    NUXT_CONFIG to "",
  ) {
    assertNull(readAction { nuxtApplication().nuxtVersion })
  }

  private fun doTest(vararg files: Pair<String, String>, test: suspend () -> Unit): Unit = timeoutRunBlocking {
    val all = files.toList() + listOf(COMPONENT to "<template><div/></template>",
                                      PolyContext.POLY_SYMBOLS_CONTEXT_FILE to """{ "framework": "vue" }""")
    for ((path, content) in all) {
      myFixture.addFileToProject(path, content)
    }
    withContext(Dispatchers.EDT) {
      UIUtil.dispatchAllInvocationEvents()
    }
    // The fixture refreshes the file system with a write action, so find the files before the read actions of the test.
    componentFile = myFixture.tempDirFixture.getFile(COMPONENT)!!
    nuxtConfigFile = myFixture.tempDirFixture.getFile(NUXT_CONFIG)
    test()
  }

  private lateinit var componentFile: VirtualFile
  private var nuxtConfigFile: VirtualFile? = null

  private fun component(): PsiFile = PsiManager.getInstance(myFixture.project).findFile(componentFile)!!

  private fun nuxtApplication(): NuxtApplicationImpl = NuxtApplicationImpl(nuxtConfigFile!!, myFixture.project)

  private fun dependencies(vararg deps: Pair<String, String>): String =
    deps.joinToString(", ", """{ "dependencies": { """, " } }") { (name, range) -> "\"$name\": \"$range\"" }

  private fun packageJson(name: String, version: String): String =
    """{ "name": "$name", "version": "$version" }"""

  private companion object {
    const val COMPONENT = "src/App.vue"
    const val NUXT_CONFIG = "nuxt.config.ts"
  }
}
