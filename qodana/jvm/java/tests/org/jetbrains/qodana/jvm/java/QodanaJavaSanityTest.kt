package org.jetbrains.qodana.jvm.java

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture.Companion.runTest
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaJavaSanityTest")
@TestApplication
class QodanaJavaSanityTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "java", "test-data"))

  @Test
  fun `testUnresolved references`(): Unit = runTest {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        disableSanityInspections = false
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun `testUnresolved references in javadoc`(): Unit = runTest {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        disableSanityInspections = false
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }
}