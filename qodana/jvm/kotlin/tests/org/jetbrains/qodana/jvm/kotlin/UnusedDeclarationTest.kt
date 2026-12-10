package org.jetbrains.qodana.jvm.kotlin

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/UnusedDeclarationTest")
@TestApplication
class UnusedDeclarationTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "kotlin", "test-data"))

  @Test
  fun `testUnused declaration no kotlin findings`() {
    doTest()
  }

  @Test
  fun `testUnused declaration java findings`() {
    doTest()
  }

  private fun doTest() {
    setUpConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  private fun setUpConfig() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:unused"),
      )
    }
  }
}