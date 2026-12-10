package org.jetbrains.qodana.js

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test
import java.nio.file.Path

@TestApplication
class DisabledCodeInjectionsTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Path.of(PluginPathManager.getPluginHomePath("qodana"), "core", "test-data"))

  @Test
  fun `html in js strings disabled`(): Unit = runBlocking {
    qodana.runBeforeAnalysis { config, project ->
      QodanaDisableJsInjections().configureForQodana(config, project)
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }
}
