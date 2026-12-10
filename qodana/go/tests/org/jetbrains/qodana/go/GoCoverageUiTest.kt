package org.jetbrains.qodana.go

import com.goide.execution.testing.coverage.GoCoverageEngine
import com.goide.execution.testing.coverage.GoCoverageProjectData
import com.intellij.coverage.view.CoverageViewManager
import com.intellij.openapi.project.guessProjectDir
import com.intellij.rt.coverage.data.LineCoverage
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.coverage.CHANGED_LINES_ARTIFACT_ID
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageProjectFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageUiFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.io.path.absolute
import kotlin.io.path.pathString
import kotlin.time.Duration.Companion.minutes

private const val SOURCE_CLASS = "GoCoverageInspectionTest"

@TestApplication
class GoCoverageUiTest {
  private val projectFixture = qodanaCoverageProjectFixture({ QodanaCoverageInspectionFixture.TEST_DATA.resolve(SOURCE_CLASS).resolve("sources") })
  private val coverage by qodanaCoverageUiFixture(projectFixture, SOURCE_CLASS)

  @Test
  fun loadsRegularCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf(
      GO_COVERAGE to coverage.coverageArtifact("go", "GoCoverageEngine.out", GO_COVERAGE),
      GO_PROJECT_DATA to goProjectDataArtifact("go"),
    )
    coverage.highlightCoverageReport(metadata)

    val bundle = coverage.manager.currentSuitesBundle
    assertNotNull(bundle, "Coverage suite was not opened")
    assertTrue(bundle!!.coverageEngine is GoCoverageEngine, "Unexpected engine: ${bundle.coverageEngine}")
    assertEquals(1, coverage.manager.activeSuites().size)
    assertNotNull(CoverageViewManager.getInstance(coverage.project).getView(bundle), "Coverage view was not created")

    coverage.assertCoverageTree(bundle, """
      -sources
       coverage.go
       not_covered.go
    """.trimIndent())

    coverage.openFileInEditor("coverage.go")
    assertEquals(
      mapOf(
        3 to LineCoverage.FULL, 4 to LineCoverage.FULL, 5 to LineCoverage.FULL,
        7 to LineCoverage.FULL, 8 to LineCoverage.FULL, 9 to LineCoverage.FULL, 10 to LineCoverage.FULL,
        11 to LineCoverage.NONE, 12 to LineCoverage.NONE, 13 to LineCoverage.NONE,
        16 to LineCoverage.NONE, 17 to LineCoverage.NONE, 18 to LineCoverage.NONE, 19 to LineCoverage.NONE, 20 to LineCoverage.NONE,
        22 to LineCoverage.FULL, 23 to LineCoverage.FULL, 24 to LineCoverage.FULL, 25 to LineCoverage.FULL, 26 to LineCoverage.FULL,
        27 to LineCoverage.FULL, 28 to LineCoverage.FULL, 29 to LineCoverage.FULL,
        30 to LineCoverage.FULL, 31 to LineCoverage.FULL,
        34 to LineCoverage.FULL,
        35 to LineCoverage.PARTIAL,
        36 to LineCoverage.NONE, 37 to LineCoverage.NONE, 38 to LineCoverage.NONE, 39 to LineCoverage.NONE,
        40 to LineCoverage.PARTIAL,
        41 to LineCoverage.NONE, 42 to LineCoverage.NONE, 43 to LineCoverage.NONE,
        44 to LineCoverage.PARTIAL,
        45 to LineCoverage.NONE, 46 to LineCoverage.NONE,
        47 to LineCoverage.FULL,
        57 to LineCoverage.FULL, 58 to LineCoverage.FULL, 59 to LineCoverage.FULL,
        61 to LineCoverage.NONE, 62 to LineCoverage.NONE, 63 to LineCoverage.NONE, 64 to LineCoverage.NONE, 65 to LineCoverage.NONE,
        67 to LineCoverage.FULL, 68 to LineCoverage.FULL, 69 to LineCoverage.FULL, 70 to LineCoverage.FULL, 71 to LineCoverage.FULL, 72 to LineCoverage.FULL,
        74 to LineCoverage.NONE, 75 to LineCoverage.NONE, 76 to LineCoverage.NONE, 77 to LineCoverage.NONE,
        78 to LineCoverage.NONE, 79 to LineCoverage.NONE, 80 to LineCoverage.NONE, 81 to LineCoverage.NONE, 82 to LineCoverage.NONE, 83 to LineCoverage.NONE,
      ),
      coverage.gutterCoverage("coverage.go"),
    )
    coverage.openFileInEditor("not_covered.go")
    assertEquals(
      mapOf(
        3 to LineCoverage.FULL, 4 to LineCoverage.FULL, 5 to LineCoverage.FULL,
        7 to LineCoverage.NONE, 8 to LineCoverage.NONE, 9 to LineCoverage.NONE,
        11 to LineCoverage.NONE, 12 to LineCoverage.NONE, 13 to LineCoverage.NONE,
      ),
      coverage.gutterCoverage("not_covered.go"),
    )

    coverage.openFileInEditor("coverage_test.go")
    assertTrue(
      coverage.gutterCoverage("coverage_test.go").isNullOrEmpty(),
      "coverage_test.go should not be highlighted"
    )

    coverage.openFileInEditor("not_reported.go")
    assertTrue(
      coverage.gutterCoverage("not_reported.go").isNullOrEmpty(),
      "not_reported.go should not be highlighted"
    )
  }

  @Test
  fun loadsIncrementalCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf(
      GO_COVERAGE to coverage.coverageArtifact("incrementalSecondStage", "GoCoverageEngine.out", GO_COVERAGE),
      GO_PROJECT_DATA to goProjectDataArtifact("incrementalSecondStage"),
      CHANGED_LINES_ARTIFACT_ID to coverage.changedLinesArtifact("incrementalSecondStage"),
    )
    coverage.highlightCoverageReport(metadata)

    val bundle = coverage.manager.currentSuitesBundle
    assertNotNull(bundle, "Coverage suite was not opened")
    assertNotNull(CoverageViewManager.getInstance(coverage.project).getView(bundle!!), "Coverage view was not created")

    coverage.assertCoverageTree(bundle, """
      -sources
       coverage.go
    """.trimIndent())

    coverage.openFileInEditor("coverage.go")
    assertEquals(
      mapOf(
        34 to LineCoverage.FULL,
        35 to LineCoverage.PARTIAL,
        36 to LineCoverage.NONE, 37 to LineCoverage.NONE, 38 to LineCoverage.NONE, 39 to LineCoverage.NONE,
        40 to LineCoverage.PARTIAL,
        41 to LineCoverage.NONE, 42 to LineCoverage.NONE, 43 to LineCoverage.NONE,
        44 to LineCoverage.PARTIAL,
        45 to LineCoverage.NONE, 46 to LineCoverage.NONE,
      ),
      coverage.gutterCoverage("coverage.go"),
    )

    coverage.openFileInEditor("not_covered.go")
    assertTrue(
      coverage.gutterCoverage("not_covered.go").isNullOrEmpty(),
      "not_covered.go should not be highlighted in incremental report"
    )

    coverage.openFileInEditor("coverage_test.go")
    assertTrue(
      coverage.gutterCoverage("coverage_test.go").isNullOrEmpty(),
      "coverage_test.go should not be highlighted"
    )

    coverage.openFileInEditor("not_reported.go")
    assertTrue(
      coverage.gutterCoverage("not_reported.go").isNullOrEmpty(),
      "not_reported.go should not be highlighted"
    )

    (bundle.coverageData as? GoCoverageProjectData)?.apply {
      val fileToHits = mutableMapOf<String, Long>()
      processFiles { fileData ->
        fileData.myRangesData.forEach { rangeData ->
          val newValue = fileToHits.getOrPut(fileData.myFilePath) { 0L } + rangeData.value.hits
          fileToHits[fileData.myFilePath] = newValue
        }
        true
      }
      val coveredFile = coverage.project.guessProjectDir()?.findFileByRelativePath("coverage.go")?.toNioPath()?.absolute()?.pathString
      assertNotNull(coveredFile)
      assertTrue(fileToHits[coveredFile!!] == 7L, "Seven hits overall should remain in coverage.go after filtering")
      assertTrue(fileToHits.size == 1, "Only one file should contain hits")
    }
  }

  private fun goProjectDataArtifact(scenario: String): GoCoverageProjectDataArtifact {
    val golden = coverage.testData
      .resolve(SOURCE_CLASS)
      .resolve(scenario)
      .resolve("artifacts")
      .resolve(GO_PROJECT_DATA_FILE_NAME)
    return GoCoverageProjectDataArtifact(GO_PROJECT_DATA, golden)
  }
}
