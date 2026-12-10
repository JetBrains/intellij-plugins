package org.jetbrains.qodana.jvm.kotlin

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture.Companion.runTest
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data")
@TestApplication
class KotlinCoverageTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "kotlin", "test-data"))

  @BeforeEach
  fun before() {
    val coveragePath = qodana.getTestDataPath("coverage").toString()
    System.setProperty("qodana.coverage.input", coveragePath)
  }

  @AfterEach
  fun after() {
    System.clearProperty("qodana.coverage.input")
  }

  @Test
  fun testKotlin(): Unit = runTest {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:JvmCoverageInspection"),
        disableSanityInspections = true,
        coverage = it.coverage.copy(
          reportProblems = true
        )
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }
}