package org.jetbrains.qodana.js

import com.intellij.coverage.view.CoverageViewManager
import com.intellij.javascript.testing.coverage.jest.JestCoverageEngine
import com.intellij.rt.coverage.data.LineCoverage
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.coverage.CHANGED_LINES_ARTIFACT_ID
import org.jetbrains.qodana.report.ReportMetadata
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageProjectFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageUiFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.minutes

@TestApplication
class JsCoverageUiTest {
  private val projectFixture = qodanaCoverageProjectFixture({ QodanaCoverageInspectionFixture.TEST_DATA.resolve("JsCoverageInspectionTest").resolve("sources") })
  private val coverage by qodanaCoverageUiFixture(projectFixture, "JsCoverageInspectionTest")

  @Test
  fun loadsRegularCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf<String, ReportMetadata>(
      JEST_COVERAGE to coverage.coverageArtifact("jest", "JestCoverageEngine.info", JEST_COVERAGE),
    )
    coverage.highlightCoverageReport(metadata)

    val bundle = coverage.manager.currentSuitesBundle
    assertNotNull(bundle, "Coverage suite was not opened")
    assertTrue(bundle!!.coverageEngine is JestCoverageEngine, "Unexpected engine: ${bundle.coverageEngine}")
    assertEquals(1, coverage.manager.activeSuites().size)

    // The cloud artifact stores project-relative paths; they must be remapped to absolute paths under the project.
    val projectDir = coverage.projectBasePath()
    val nonAbsoluteClass = bundle.coverageData!!.classes.keys.find { !it.startsWith(projectDir) }
    assertTrue(nonAbsoluteClass == null, "Expected an absolute paths, got $nonAbsoluteClass")

    // The tool window view is created and activated through QodanaCoverageToolWindowActivator.
    assertNotNull(CoverageViewManager.getInstance(coverage.project).getView(bundle), "Coverage view was not created")

    // Full report: both covered files are shown in the tool window tree.
    coverage.assertCoverageTree(bundle, """
      -sources
       FooCls.ts
       javascript.js
    """.trimIndent())

    // Full report: every executable line of FooCls.ts is painted in the gutter.
    coverage.openFileInEditor("FooCls.ts")
    assertEquals(
      mapOf(
        7 to LineCoverage.FULL, 8 to LineCoverage.NONE, 10 to LineCoverage.FULL, 15 to LineCoverage.FULL,
        19 to LineCoverage.FULL, 20 to LineCoverage.FULL, 21 to LineCoverage.FULL, 23 to LineCoverage.FULL,
        27 to LineCoverage.NONE, 28 to LineCoverage.NONE, 30 to LineCoverage.NONE, 31 to LineCoverage.NONE,
        32 to LineCoverage.NONE, 35 to LineCoverage.FULL, 36 to LineCoverage.NONE, 42 to LineCoverage.FULL,
        44 to LineCoverage.NONE, 45 to LineCoverage.NONE, 51 to LineCoverage.NONE, 55 to LineCoverage.FULL,
        64 to LineCoverage.NONE, 65 to LineCoverage.NONE, 67 to LineCoverage.NONE,
      ),
      coverage.gutterCoverage("FooCls.ts"),
    )

    coverage.openFileInEditor("javascript.js")
    assertEquals(
      mapOf(1 to LineCoverage.FULL, 2 to LineCoverage.FULL, 3 to LineCoverage.NONE, 4 to LineCoverage.NONE, 5 to LineCoverage.NONE),
      coverage.gutterCoverage("javascript.js"),
    )

    coverage.openFileInEditor("FooCls.test.ts")
    assertTrue(
      coverage.gutterCoverage("FooCls.test.ts").isNullOrEmpty(),
      "FooCls.test.ts should not be highlighted"
    )

    coverage.openFileInEditor("javascript.test.js")
    assertTrue(
      coverage.gutterCoverage("javascript.test.js").isNullOrEmpty(),
      "javascript.test.js should not be highlighted"
    )
  }

  @Test
  fun loadsIncrementalCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf(
      JEST_COVERAGE to coverage.coverageArtifact("incrementalSecondStage", "JestCoverageEngine.info", JEST_COVERAGE),
      CHANGED_LINES_ARTIFACT_ID to coverage.changedLinesArtifact("incrementalSecondStage"),
    )
    coverage.highlightCoverageReport(metadata)

    val bundle = coverage.manager.currentSuitesBundle
    assertNotNull(bundle, "Coverage suite was not opened")
    assertEquals(1, coverage.manager.activeSuites().size)
    assertNotNull(CoverageViewManager.getInstance(coverage.project).getView(bundle!!), "Coverage view was not created")

    // Incremental report: data is filtered to the changed lines, so only FooCls.ts is shown in the tool window tree.
    coverage.assertCoverageTree(bundle, """
      -sources
       FooCls.ts
    """.trimIndent())

    // Incremental report: only the changed lines of FooCls.ts are painted in the gutter.
    coverage.openFileInEditor("FooCls.ts")
    assertEquals(
      mapOf(
        19 to LineCoverage.FULL, 20 to LineCoverage.FULL, 21 to LineCoverage.FULL,
        27 to LineCoverage.NONE, 28 to LineCoverage.NONE, 30 to LineCoverage.NONE,
        31 to LineCoverage.NONE, 32 to LineCoverage.NONE,
        64 to LineCoverage.NONE, 65 to LineCoverage.NONE,
      ),
      coverage.gutterCoverage("FooCls.ts"),
    )

    coverage.openFileInEditor("javascript.js")
    assertTrue(
      coverage.gutterCoverage("javascript.js").isNullOrEmpty(),
      "javascript.js should not be highlighted in incremental report"
    )

    coverage.openFileInEditor("FooCls.test.ts")
    assertTrue(
      coverage.gutterCoverage("FooCls.test.ts").isNullOrEmpty(),
      "FooCls.test.ts should not be highlighted"
    )

    coverage.openFileInEditor("javascript.test.js")
    assertTrue(
      coverage.gutterCoverage("javascript.test.js").isNullOrEmpty(),
      "javascript.test.js should not be highlighted"
    )
  }
}
