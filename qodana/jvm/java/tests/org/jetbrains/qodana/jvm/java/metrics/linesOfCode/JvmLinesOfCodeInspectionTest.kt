package org.jetbrains.qodana.jvm.java.metrics.linesOfCode

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.replaceService
import com.intellij.util.application
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.cloud.api.IjQDCloudClientProvider
import org.jetbrains.qodana.cloud.api.IjQDCloudClientProviderTestImpl
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/JvmLinesOfCodeInspectionTest")
@TestApplication
class JvmLinesOfCodeInspectionTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "java", "test-data"))

  @BeforeEach
  fun setUp() {
    application.replaceService(IjQDCloudClientProvider::class.java, IjQDCloudClientProviderTestImpl(), qodana.testRootDisposable)
    qodana.manager.registerEmbeddedProfilesTestProvider()
  }

  private fun updateConfig(
    includeInspections: List<InspectScope> = listOf(InspectScope("JvmLinesOfCodeInspection")),
    profile: QodanaProfileConfig = QodanaProfileConfig.named("empty")
  ) {
    qodana.updateQodanaConfig {
      it.copy(
        include = includeInspections,
        profile = profile
      )
    }
  }

  @Test
  fun testBlockCommentsOnTheSameLineAsCode(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testEmptyFile(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testFileWithCodeOnly(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testFileWithCommentsOnly(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testFileWithDocComments(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testFileWithLineComments(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testFileWithWhitespacesOnly(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testLineCommentsOnTheSameLineAsCode(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testAllCodeOnTheSameLine(): Unit = runBlocking {
    updateConfig()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

}