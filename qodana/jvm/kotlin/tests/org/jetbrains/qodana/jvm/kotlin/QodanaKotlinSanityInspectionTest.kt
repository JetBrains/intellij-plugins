package org.jetbrains.qodana.jvm.kotlin

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture.Companion.runTest
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerTestCase
import org.junit.Test
import java.nio.file.Path
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaKotlinSanityInspectionTest")
class QodanaKotlinSanityInspectionTest : QodanaRunnerTestCase() {
  override val testData: Path = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "kotlin", "test-data")

  @Test
  fun `testUnresolved imports`(): Unit = runTest {
    updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:KotlinConstantConditions"),
        disableSanityInspections = false,
        fileSuspendThreshold = Int.MAX_VALUE,
        moduleSuspendThreshold = Int.MAX_VALUE,
        projectSuspendThreshold = Int.MAX_VALUE
      )
    }
    runAnalysis()
    assertSarifResults()
  }

  @Test
  fun `testUnresolved types`(): Unit = runTest {
    updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:KotlinConstantConditions"),
        disableSanityInspections = false,
        fileSuspendThreshold = Int.MAX_VALUE,
        moduleSuspendThreshold = Int.MAX_VALUE,
        projectSuspendThreshold = Int.MAX_VALUE
      )
    }
    runAnalysis()
    assertSarifResults()
  }

}