package org.jetbrains.qodana.jvm.java

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaStructuralSearchTest")
@TestApplication
class QodanaStructuralSearchTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "java", "test-data"))

  @Test
  fun testProfileWithDisabledRule() {
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testProfileWithDisabledRuleAndExclude() {
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testExcludePaths() {
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testExcludeByUUID() {
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testExcludePathByUUID() {
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testIncludeByUUID() {
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testIncludePathByUUID() {
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }
}