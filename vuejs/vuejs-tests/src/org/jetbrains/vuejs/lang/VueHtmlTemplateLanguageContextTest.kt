// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang

import com.intellij.lang.Language
import com.intellij.lang.html.HTMLLanguage
import com.intellij.openapi.application.EDT
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.context.PolyContextProvider
import com.intellij.polySymbols.context.impl.PolyContextProviderExtensionPoint
import com.intellij.polySymbols.html.HTML_TEMPLATE_LANGUAGE_HTML
import com.intellij.polySymbols.html.KIND_HTML_TEMPLATE_LANGUAGE
import com.intellij.polySymbols.testFramework.hybridFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import org.jetbrains.vuejs.lang.html.VueLanguage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.minutes

/**
 * The PolyContext kind [KIND_HTML_TEMPLATE_LANGUAGE] selects the language of an HTML file before the `framework` kind does.
 */
@TestApplication
class VueHtmlTemplateLanguageContextTest {
  private val hybrid by hybridFixture(getVueTestDataPath())
  private val myFixture get() = hybrid.fixture

  @Test
  fun `an HTML file of a Vue project gets the Vue language`(): Unit = timeoutRunBlocking(timeout = 2.minutes, context = Dispatchers.EDT) {
    myFixture.configureVueDependencies()
    assertEquals(VueLanguage, languageOfHtmlFile("vueProject.html"))
  }

  @Test
  fun `the value html of a ws-context file gives plain HTML`(): Unit = timeoutRunBlocking(timeout = 2.minutes, context = Dispatchers.EDT) {
    myFixture.configureVueDependencies()
    myFixture.addFileToProject(PolyContext.POLY_SYMBOLS_CONTEXT_FILE,
                               """{ "$KIND_HTML_TEMPLATE_LANGUAGE": "$HTML_TEMPLATE_LANGUAGE_HTML" }""")
    assertEquals(HTMLLanguage.INSTANCE, languageOfHtmlFile("plainHtml.html"))
  }

  @Test
  fun `the value vue of a ws-context file gives the Vue language without a vue dependency`(): Unit =
    timeoutRunBlocking(timeout = 2.minutes, context = Dispatchers.EDT) {
      myFixture.addFileToProject(PolyContext.POLY_SYMBOLS_CONTEXT_FILE, """{ "$KIND_HTML_TEMPLATE_LANGUAGE": "vue" }""")
      assertEquals(VueLanguage, languageOfHtmlFile("forcedVue.html"))
    }

  @Test
  fun `a value of another plugin keeps the HTML language`(): Unit = timeoutRunBlocking(timeout = 2.minutes, context = Dispatchers.EDT) {
    myFixture.configureVueDependencies()
    PolyContext.POLY_SYMBOLS_CONTEXT_EP
      .point
      ?.registerExtension(
        PolyContextProviderExtensionPoint(
          KIND_HTML_TEMPLATE_LANGUAGE,
          object : PolyContextProvider {
            override fun getContextName(project: Project, file: VirtualFile): String? =
              "server-template".takeIf { file.name == "serverTemplate.html" }
          }),
        myFixture.testRootDisposable)
    assertEquals(HTMLLanguage.INSTANCE, languageOfHtmlFile("serverTemplate.html"))
  }

  private fun languageOfHtmlFile(fileName: String): Language =
    myFixture.configureByText(fileName, "<div></div>").viewProvider.baseLanguage
}
