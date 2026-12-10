package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture.Companion.runTest
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaConfig
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.QodanaProjectLoader
import org.jetbrains.qodana.util.QodanaMessageReporter
import org.junit.jupiter.api.Test
import kotlin.io.path.Path

@TestApplication
class QodanaProjectLoaderTest {
  @Test
  fun `open project should fail with configuration error when project path does not exist`() = runTest {
    val config = QodanaConfig.fromYaml(
      Path("/absolutely/does/not/exist"),
      Path("/output/is/ignored"),
      resultsStorage = Path("/yet/another/ignored/path"),
      outputFormat = OutputFormat.SARIF_AND_PROJECT_STRUCTURE
    )

    val error = runCatching { QodanaProjectLoader(QodanaMessageReporter.EMPTY).openProject(config) }.exceptionOrNull()

    assertThat(error).isExactlyInstanceOf(QodanaConfigurationException::class.java)
  }
}
