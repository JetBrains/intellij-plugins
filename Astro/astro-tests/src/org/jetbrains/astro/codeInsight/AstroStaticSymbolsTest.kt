// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.astro.codeInsight

import com.intellij.lang.javascript.frameworks.JSXmlAttributePathUtil.ROOT_DIRECTORIES_KIND
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbolQualifiedName
import com.intellij.polySymbols.documentation.PolySymbolDocumentationTarget
import com.intellij.polySymbols.html.HTML_ATTRIBUTES
import com.intellij.polySymbols.html.HTML_ATTRIBUTE_VALUES
import com.intellij.polySymbols.html.HTML_ELEMENTS
import com.intellij.polySymbols.query.PolySymbolQueryExecutor
import com.intellij.polySymbols.query.PolySymbolQueryExecutorFactory
import com.intellij.polySymbols.testFramework.query.printMatches
import com.intellij.polySymbols.testFramework.query.printSymbolTree
import com.intellij.psi.PsiManager
import com.intellij.testFramework.assertEqualsToFile
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.asSafely
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.astro.getAstroTestDataPath
import org.jetbrains.astro.polySymbols.ASTRO_CLIENT_DIRECTIVES
import org.jetbrains.astro.polySymbols.ASTRO_COMMON_DIRECTIVES
import org.jetbrains.astro.polySymbols.ASTRO_SCRIPT_STYLE_DIRECTIVES
import org.jetbrains.astro.polySymbols.ASTRO_STYLE_DIRECTIVES
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Checks the static Astro symbols.
 * The golden file keeps the result, so a change of the source of the symbols must not change it.
 */
@TestApplication
class AstroStaticSymbolsTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @Test
  fun staticSymbols(): Unit = timeoutRunBlocking {
    val virtualFile = withContext(Dispatchers.EDT) {
      myFixture.addFileToProject("index.astro", "<div></div>").virtualFile
    }
    val actual = readAction {
      val file = PsiManager.getInstance(myFixture.project).findFile(virtualFile)!!
      val executor = PolySymbolQueryExecutorFactory.create(file.findElementAt(1)!!, false)
      printSymbolTree(executor, listOf(HTML_ELEMENTS, HTML_ATTRIBUTES, ROOT_DIRECTORIES_KIND),
                      nestedKinds = listOf(HTML_ATTRIBUTES), filter = ::isAstroSymbol) +
      printSymbolTree(executor, DIRECTIVE_KINDS, nestedKinds = listOf(HTML_ATTRIBUTE_VALUES)) +
      executor.printMatches(HTML_ATTRIBUTES.withName("class:list")) +
      executor.printMatches(HTML_ATTRIBUTES.withName("client:only")) +
      executor.printMatches(HTML_ELEMENTS.withName("style"), HTML_ATTRIBUTES.withName("is:global")) +
      executor.printMatches(HTML_ELEMENTS.withName("script"), HTML_ATTRIBUTES.withName("define:vars"))
    }
    assertEqualsToFile("staticSymbols.txt", File("${getAstroTestDataPath()}/codeInsight/staticSymbols/staticSymbols.txt"), actual)
  }

  private fun PolySymbolQueryExecutor.printMatches(vararg path: PolySymbolQualifiedName): String =
    "== match ${path.joinToString("/")}\n" + printMatches(nameMatchQuery(path.toList()).run()) + "\n"

  private fun isAstroSymbol(symbol: PolySymbol): Boolean =
    symbol.getDocumentationTarget(null).asSafely<PolySymbolDocumentationTarget>()
      ?.documentation?.library?.substringBefore('@') == "astro"

  private companion object {
    val DIRECTIVE_KINDS = listOf(ASTRO_COMMON_DIRECTIVES, ASTRO_CLIENT_DIRECTIVES, ASTRO_STYLE_DIRECTIVES, ASTRO_SCRIPT_STYLE_DIRECTIVES)
  }
}
