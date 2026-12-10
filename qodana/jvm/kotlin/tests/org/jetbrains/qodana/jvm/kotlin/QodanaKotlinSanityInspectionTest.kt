package org.jetbrains.qodana.jvm.kotlin

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture.Companion.runTest
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaKotlinSanityInspectionTest")
@TestApplication
class QodanaKotlinSanityInspectionTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "kotlin", "test-data"))

  @Test
  fun `testUnresolved imports`(): Unit = runTest {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:KotlinConstantConditions"),
        disableSanityInspections = false,
        fileSuspendThreshold = Int.MAX_VALUE,
        moduleSuspendThreshold = Int.MAX_VALUE,
        projectSuspendThreshold = Int.MAX_VALUE
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun `testUnresolved types`(): Unit = runTest {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:KotlinConstantConditions"),
        disableSanityInspections = false,
        fileSuspendThreshold = Int.MAX_VALUE,
        moduleSuspendThreshold = Int.MAX_VALUE,
        projectSuspendThreshold = Int.MAX_VALUE
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

}