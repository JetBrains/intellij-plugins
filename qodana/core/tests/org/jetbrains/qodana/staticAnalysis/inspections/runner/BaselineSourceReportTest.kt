package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.qodana.sarif.SarifUtil
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaBaseline
import org.jetbrains.qodana.staticAnalysis.sarif.getOrAssignProperties
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.nio.file.Files
import java.nio.file.Path

/** Tests the baseline source that the run writes to the report after it compares the report with the baseline. */
@TestApplication
class BaselineSourceReportTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  // Any run with a baseline file fits, so all tests share the data of one.
  private val qodana by qodanaRunnerFixture(projectFixture, testDataBasePath = { _, _ -> Path.of("QodanaRunnerTest", "baseline, new results") })

  @Test
  fun `a local baseline file gives the local source`() {
    qodana.runAnalysis()

    assertEquals("LOCAL", reportedBaselineSource())
  }

  @Test
  fun `a report that was compared with a cloud baseline gives the local source as the next baseline`() {
    // A report carries the source and not the origin, so a run that uses it as the baseline does not chain CLOUD.
    useCloudComparedReportAsBaseline()

    qodana.runAnalysis()

    assertEquals("LOCAL", reportedBaselineSource())
  }

  @Test
  fun `a run without a baseline gives the none source`() {
    qodana.updateQodanaConfig { it.copy(baseline = QodanaBaseline.None) }

    qodana.runAnalysis()

    assertEquals("NONE", reportedBaselineSource())
  }

  @Test
  fun `a missing baseline file gives the none source`() {
    qodana.updateQodanaConfig { it.copy(baseline = QodanaBaseline.Local(Path.of("missing.sarif.json"))) }

    qodana.runAnalysis()

    assertEquals("NONE", reportedBaselineSource())
  }

  @Test
  fun `a cloud baseline downloads once, gives the cloud source and is deleted after the comparison`() {
    val cloudFile = Path.of(qodana.project.basePath!!).resolve("cloud-baseline.sarif.json")
    var downloads = 0
    val cloud = QodanaBaseline.Cloud {
      downloads++
      Files.copy(qodana.getTestDataPath("baseline-results.sarif.json"), cloudFile)
    }
    qodana.updateQodanaConfig { it.copy(baseline = cloud) }

    qodana.runAnalysis()

    assertEquals("CLOUD", reportedBaselineSource())
    assertEquals(1, downloads)
    assertFalse(Files.exists(cloudFile))
  }

  @Test
  fun `a failed analysis does not download the cloud baseline`() {
    var downloads = 0
    val cloud = QodanaBaseline.Cloud {
      downloads++
      null
    }
    qodana.updateQodanaConfig { it.copy(baseline = cloud, stopThreshold = 1) }

    assertThrows<ProcessCanceledException> { qodana.runAnalysis() }

    assertEquals(0, downloads)
  }

  @Test
  fun `reading the rules of the baseline does not download the cloud baseline`() {
    var downloads = 0
    val cloud = QodanaBaseline.Cloud {
      downloads++
      null
    }
    qodana.updateQodanaConfig { it.copy(baseline = cloud) }

    // The rule names of the summary and the license audit read the baseline without results.
    assertNull(runBlocking { getBaselineReport(qodana.qodanaConfig, includeResults = false) })

    assertEquals(0, downloads)
  }

  @Test
  fun `a cloud baseline without a file gives the none source`() {
    qodana.updateQodanaConfig { it.copy(baseline = QodanaBaseline.Cloud { null }) }

    qodana.runAnalysis()

    assertEquals("NONE", reportedBaselineSource())
  }

  private fun reportedBaselineSource(): Any? = qodana.manager.sarifRun.properties?.get("baselineSource")

  /** Makes the run use a copy of the baseline of the test data, marked like a report that was compared with a cloud baseline. */
  private fun useCloudComparedReportAsBaseline() {
    val report = SarifUtil.readReport(qodana.getTestDataPath("baseline-results.sarif.json"))
    for (run in report.runs) {
      run.getOrAssignProperties()["baselineSource"] = "CLOUD"
    }
    val file = Path.of(qodana.project.basePath!!).resolve("baseline.sarif.json")
    Files.newBufferedWriter(file).use { SarifUtil.writeReport(it, report) }
    qodana.updateQodanaConfig { it.copy(baseline = QodanaBaseline.Local(file)) }
  }
}
