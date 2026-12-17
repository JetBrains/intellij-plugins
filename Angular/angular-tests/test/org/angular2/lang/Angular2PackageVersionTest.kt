// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.lang

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.context.PolyContext
import com.intellij.psi.PsiManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.lang.Angular2LangUtil.AngularVersion
import org.angular2.lang.expr.service.isAngularTypeScriptServiceEnabled
import org.angular2.lang.html.Angular2TemplateSyntax
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/**
 * Checks that the `@angular/core` version selects the template syntax and the result of [Angular2LangUtil.isAtLeastAngularVersion].
 */
@TestApplication
class Angular2PackageVersionTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @ParameterizedTest
  @CsvSource(
    "16.2.8, V_2, V_16, V_17",
    "17.1.0, V_17, V_17, V_17_2",
    "17.3.0, V_17, V_17_2, V_18",
    "18.0.5, V_17, V_18, V_19",
    "18.1.0, V_18_1, V_18, V_19",
    "19.2.1, V_18_1, V_19_2, V_20",
    "20.2.0-next.1, V_20, V_20_2, V_21",
    "21.2.0, V_20, V_21_2, V_22",
    "22.0.0, V_22, V_22, V_22_2",
  )
  fun `the installed version selects the syntax`(
    version: String, syntax: Angular2TemplateSyntax, atLeast: AngularVersion, notAtLeast: AngularVersion,
  ): Unit = doTest(
    // The declared range has another lower bound, so the check shows that the installed version wins.
    "package.json" to dependencies("^2.0.0"),
    "node_modules/@angular/core/package.json" to """{ "name": "@angular/core", "version": "$version" }""",
  ) {
    checkSyntax(syntax)
    checkVersion(atLeast, true)
    checkVersion(notAtLeast, false)
  }

  @Test
  fun `the lower bound of a declared range selects the syntax`(): Unit = doTest(
    "package.json" to dependencies("^19.2.0"),
  ) {
    checkSyntax(Angular2TemplateSyntax.V_18_1)
    checkVersion(AngularVersion.V_19_2, true)
    checkVersion(AngularVersion.V_20, false)
  }

  @Test
  fun `a range without a lower bound counts as 18_1`(): Unit = doTest(
    "package.json" to dependencies("latest"),
  ) {
    checkSyntax(Angular2TemplateSyntax.V_18_1)
    checkVersion(AngularVersion.V_18, true)
    checkVersion(AngularVersion.V_19, false)
  }

  @Test
  fun `a star range counts as 18_1`(): Unit = doTest(
    "package.json" to dependencies("*"),
  ) {
    checkSyntax(Angular2TemplateSyntax.V_18_1)
    checkVersion(AngularVersion.V_18, true)
    checkVersion(AngularVersion.V_19, false)
  }

  @Test
  fun `no angular core package gives the first syntax`(): Unit = doTest(
    "package.json" to """{ "dependencies": { "foo": "1.0.0" } }""",
  ) {
    checkSyntax(Angular2TemplateSyntax.V_2)
    checkVersion(AngularVersion.V_2, true)
    checkVersion(AngularVersion.V_10, false)
  }

  @Test
  fun `the template syntax context wins over the version`(): Unit = doTest(
    "package.json" to dependencies("^20.0.0"),
    PolyContext.POLY_SYMBOLS_CONTEXT_FILE to """{ "angular-template-syntax": "V_17" }""",
  ) {
    checkSyntax(Angular2TemplateSyntax.V_17)
    checkVersion(AngularVersion.V_20, true)
  }

  @Test
  fun `the version context wins over the package version`(): Unit = doTest(
    "package.json" to dependencies("^20.0.0"),
    PolyContext.POLY_SYMBOLS_CONTEXT_FILE to """{ "angular-version": "V_18" }""",
  ) {
    checkVersion(AngularVersion.V_18, true)
    checkVersion(AngularVersion.V_19, false)
    // The version context selects no template syntax, as before the package version API.
    checkSyntax(Angular2TemplateSyntax.V_20)
  }

  @Test
  fun `the version context applies without angular core`(): Unit = doTest(
    "package.json" to """{ "dependencies": { "foo": "1.0.0" } }""",
    PolyContext.POLY_SYMBOLS_CONTEXT_FILE to """{ "angular-version": "V_19_2" }""",
  ) {
    checkVersion(AngularVersion.V_19_2, true)
    checkVersion(AngularVersion.V_20, false)
  }

  @Test
  fun `an unknown version context falls back to the package version`(): Unit = doTest(
    "package.json" to dependencies("^20.0.0"),
    PolyContext.POLY_SYMBOLS_CONTEXT_FILE to """{ "angular-version": "V_99" }""",
  ) {
    checkVersion(AngularVersion.V_20, true)
    checkVersion(AngularVersion.V_20_1, false)
  }

  @Test
  fun `the package version override selects the syntax`(): Unit = doTest(
    "package.json" to dependencies("^20.0.0"),
    PolyContext.POLY_SYMBOLS_CONTEXT_FILE to """{ "node-packages:@angular/core": "18.1.0" }""",
  ) {
    checkSyntax(Angular2TemplateSyntax.V_18_1)
    checkVersion(AngularVersion.V_19, false)
  }

  @ParameterizedTest
  @CsvSource(
    "^1.0.0, true",
    "^9.1.0, false",
    "^10.0.0, true",
    "latest, true",
  )
  fun `the service does not support Angular from 2 to below 10`(range: String, expected: Boolean): Unit = doTest(
    "package.json" to dependencies(range),
  ) {
    checkServiceSupport(expected)
  }

  @Test
  fun `the service support context wins over the version`(): Unit = doTest(
    "package.json" to dependencies("^9.1.0"),
    PolyContext.POLY_SYMBOLS_CONTEXT_FILE to """{ "angular-service-support": "true" }""",
  ) {
    checkServiceSupport(true)
  }

  @Test
  fun `the version context has no effect on the service support`(): Unit = doTest(
    "package.json" to dependencies("^9.1.0"),
    PolyContext.POLY_SYMBOLS_CONTEXT_FILE to """{ "angular-version": "V_20" }""",
  ) {
    checkServiceSupport(false)
  }

  private fun doTest(vararg files: Pair<String, String>, test: suspend () -> Unit): Unit = timeoutRunBlocking {
    for ((path, content) in files.toList() + listOf(TEMPLATE to "")) {
      myFixture.addFileToProject(path, content)
    }
    withContext(Dispatchers.EDT) {
      UIUtil.dispatchAllInvocationEvents()
    }
    test()
  }

  private suspend fun checkSyntax(expected: Angular2TemplateSyntax) {
    val file = myFixture.tempDirFixture.getFile(TEMPLATE)!!
    assertEquals(expected, readAction { Angular2LangUtil.getTemplateSyntax(myFixture.project, file) })
    assertEquals(expected, readAction { Angular2LangUtil.getTemplateSyntax(PsiManager.getInstance(myFixture.project).findFile(file)) })
  }

  private suspend fun checkVersion(version: AngularVersion, expected: Boolean) {
    val file = myFixture.tempDirFixture.getFile(TEMPLATE)!!
    assertEquals(expected, readAction { Angular2LangUtil.isAtLeastAngularVersion(myFixture.project, file, version) }, version.name)
    assertEquals(expected, readAction {
      Angular2LangUtil.isAtLeastAngularVersion(PsiManager.getInstance(myFixture.project).findFile(file)!!, version)
    }, version.name)
  }

  private suspend fun checkServiceSupport(expected: Boolean) {
    val file = myFixture.tempDirFixture.getFile(TEMPLATE)!!
    assertEquals(expected, readAction { isAngularTypeScriptServiceEnabled(myFixture.project, file) })
  }

  private fun dependencies(range: String): String =
    """{ "dependencies": { "@angular/core": "$range" } }"""

  private companion object {
    const val TEMPLATE = "src/app.component.html"
  }
}
