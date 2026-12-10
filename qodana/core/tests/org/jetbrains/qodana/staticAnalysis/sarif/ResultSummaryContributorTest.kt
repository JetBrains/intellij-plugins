package org.jetbrains.qodana.staticAnalysis.sarif

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.qodana.sarif.SarifUtil
import com.jetbrains.qodana.sarif.model.SarifReport
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test
import java.nio.file.Files
import kotlin.io.path.deleteIfExists

@TestDataPath($$"$CONTENT_ROOT/testData/ResultSummaryContributorTest")
@TestApplication
class ResultSummaryContributorTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture)


  private fun getSerializedValue(): Map<String, Int>? {
    val path = Files.createTempFile(null, ".sarif")
    return try {
      SarifUtil.writeReport(path, SarifReport().withRuns(listOf(qodana.manager.sarifRun)))
      SarifUtil.readReport(path)
        .runs
        .single()
        .resultSummary
    } finally {
      path.deleteIfExists()
    }
  }
  @Test
  fun `no baseline - count all`() {
    qodana.runAnalysis()

    assertThat(getSerializedValue()).isEqualTo(mapOf("total" to 3, "high" to 3))
  }

  @Test
  fun `baseline - count new`() {
    qodana.runAnalysis()

    assertThat(getSerializedValue()).isEqualTo(mapOf("total" to 1, "high" to 1))
  }
}
