package org.jetbrains.astro.service

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.testFramework.fixtures.impl.CodeInsightTestFixtureImpl
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.astro.AstroFixture
import org.jetbrains.astro.AstroTestMode
import org.jetbrains.astro.astroFixture
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class AstroServiceHighlightingTest :
  AstroServiceHighlightingTestBase() {

  @TestApplication
  class WithTsGoProxyTest :
    AstroServiceHighlightingTestBase(testMode = AstroTestMode.TS_GO_PROXY)
}

abstract class AstroServiceHighlightingTestBase(
  testMode: AstroTestMode = AstroTestMode.ASTRO_LSP,
) {

  private val astro: AstroFixture by astroFixture("codeInsight/highlighting/service", testMode)

  @BeforeEach
  fun allowDocumentChangesDuringHighlighting() {
    (astro.fixture as CodeInsightTestFixtureImpl).canChangeDocumentDuringHighlighting(true)
  }

  @Test
  fun testHighlightingUpdatesAfterRemovingDeclaration() {
    astro.doConfiguredTest {
      // The TypeScript service consumes the diagnostics of the server. Do not use `checkLspHighlighting` here.
      checkHighlighting()

      val document = getDocument(file)

      // remove declaration
      WriteCommandAction.runWriteCommandAction(project) {
        val text = document.text
        val lineStart = text.indexOf("function greet")
        val lineEnd = text.indexOf("\n", lineStart) + 1
        document.deleteString(lineStart, lineEnd)
      }

      // The highlighting pass waits for the diagnostics of the changed document. It runs once, without a retry.
      val errors = doHighlighting(HighlightSeverity.ERROR)
      assertTrue(errors.any { it.description?.contains("greet") == true }, "Expected an error on 'greet' after removing its declaration, but got: $errors")
    }
  }
}
