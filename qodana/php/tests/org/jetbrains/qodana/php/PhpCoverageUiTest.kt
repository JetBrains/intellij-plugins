package org.jetbrains.qodana.php

import com.intellij.coverage.view.CoverageViewManager
import com.intellij.php.coverage.PhpCoverageEngine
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
class PhpCoverageUiTest {
  private val projectFixture = qodanaCoverageProjectFixture({ QodanaCoverageInspectionFixture.TEST_DATA.resolve("PhpCoverageInspectionTest").resolve("sources") })
  private val coverage by qodanaCoverageUiFixture(projectFixture, "PhpCoverageInspectionTest")

  @Test
  fun loadsRegularCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf<String, ReportMetadata>(
      PHPUNIT_COVERAGE to coverage.coverageArtifact("phpunit", "PhpUnitCoverageEngine.xml", PHPUNIT_COVERAGE),
    )
    coverage.highlightCoverageReport(metadata)

    val bundle = coverage.manager.currentSuitesBundle
    assertNotNull(bundle, "Coverage suite was not opened")
    assertTrue(bundle!!.coverageEngine is PhpCoverageEngine, "Unexpected engine: ${bundle.coverageEngine}")
    assertEquals(1, coverage.manager.activeSuites().size)
    assertNotNull(CoverageViewManager.getInstance(coverage.project).getView(bundle), "Coverage view was not created")

    // index.php is not present here due to PHP check that files with zero coverage shoould be ignored
    // see com.intellij.php.coverage.PhpCoverageAnnotator.getLinesCoverageInformationString
    coverage.assertCoverageTree(bundle, """
      -sources
       -src
        FooCls.php
    """.trimIndent())

    coverage.openFileInEditor("src/FooCls.php")
    assertEquals(
      mapOf(
        7 to LineCoverage.FULL, 9 to LineCoverage.FULL,
        12 to LineCoverage.FULL,
        14 to LineCoverage.FULL, 15 to LineCoverage.FULL, 16 to LineCoverage.FULL, 18 to LineCoverage.NONE,
        21 to LineCoverage.FULL, 23 to LineCoverage.FULL, 24 to LineCoverage.FULL,
        26 to LineCoverage.NONE, 27 to LineCoverage.NONE, 28 to LineCoverage.NONE,
        31 to LineCoverage.NONE, 33 to LineCoverage.NONE, 39 to LineCoverage.NONE,
        44 to LineCoverage.FULL, 47 to LineCoverage.FULL,
        50 to LineCoverage.NONE, 51 to LineCoverage.NONE, 52 to LineCoverage.NONE,
        54 to LineCoverage.NONE, 55 to LineCoverage.NONE, 56 to LineCoverage.NONE,
        58 to LineCoverage.NONE, 59 to LineCoverage.NONE, 60 to LineCoverage.NONE,
        62 to LineCoverage.FULL, 64 to LineCoverage.FULL,
        66 to LineCoverage.NONE, 67 to LineCoverage.NONE, 68 to LineCoverage.FULL,
        71 to LineCoverage.NONE, 72 to LineCoverage.NONE,
      ),
      coverage.gutterCoverage("src/FooCls.php"),
    )
    coverage.openFileInEditor("src/index.php")
    assertEquals(
      mapOf(2 to LineCoverage.NONE),
      coverage.gutterCoverage("src/index.php"),
    )

    coverage.openFileInEditor("src/BarCls.php")
    assertTrue(
      coverage.gutterCoverage("src/BarCls.php").isNullOrEmpty(),
      "src/BarCls.php should not be highlighted"
    )

    coverage.openFileInEditor("tests/FooTest.php")
    assertTrue(
      coverage.gutterCoverage("tests/FooTest.php").isNullOrEmpty(),
      "tests/FooTest.php should not be highlighted"
    )
  }

  @Test
  fun loadsIncrementalCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf(
      PHPUNIT_COVERAGE to coverage.coverageArtifact("incrementalSecondStage", "PhpUnitCoverageEngine.xml", PHPUNIT_COVERAGE),
      CHANGED_LINES_ARTIFACT_ID to coverage.changedLinesArtifact("incrementalSecondStage"),
    )
    coverage.highlightCoverageReport(metadata)

    val bundle = coverage.manager.currentSuitesBundle
    assertNotNull(bundle, "Coverage suite was not opened")
    assertNotNull(CoverageViewManager.getInstance(coverage.project).getView(bundle!!), "Coverage view was not created")

    coverage.assertCoverageTree(bundle, """
      -sources
       -src
        FooCls.php
    """.trimIndent())

    coverage.openFileInEditor("src/FooCls.php")
    assertEquals(
      mapOf(
        21 to LineCoverage.FULL, 23 to LineCoverage.FULL, 24 to LineCoverage.FULL,
        26 to LineCoverage.NONE, 27 to LineCoverage.NONE, 28 to LineCoverage.NONE,
        71 to LineCoverage.NONE, 72 to LineCoverage.NONE,
      ),
      coverage.gutterCoverage("src/FooCls.php"),
    )

    coverage.openFileInEditor("src/index.php")
    assertTrue(
      coverage.gutterCoverage("src/index.php").isNullOrEmpty(),
      "src/index.php should not be highlighted in incremental report"
    )

    coverage.openFileInEditor("src/BarCls.php")
    assertTrue(
      coverage.gutterCoverage("src/BarCls.php").isNullOrEmpty(),
      "src/BarCls.php should not be highlighted"
    )

    coverage.openFileInEditor("tests/FooTest.php")
    assertTrue(
      coverage.gutterCoverage("tests/FooTest.php").isNullOrEmpty(),
      "tests/FooTest.php should not be highlighted"
    )
  }
}
