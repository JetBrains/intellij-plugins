package org.jetbrains.qodana.jvm.coverage

import com.intellij.coverage.JavaCoverageEngine
import com.intellij.coverage.view.CoverageViewManager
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
class JvmCoverageUiTest {
  private val projectFixture = qodanaCoverageProjectFixture({ QodanaCoverageInspectionFixture.TEST_DATA.resolve("JvmCoverageInspectionTest").resolve("sources") })
  private val coverage by qodanaCoverageUiFixture(projectFixture, "JvmCoverageInspectionTest")

  @Test
  fun loadsRegularCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf<String, ReportMetadata>(
      JVM_COVERAGE to coverage.coverageArtifact("icWithProblemReport", "JavaCoverageEngine.ic", JVM_COVERAGE),
    )
    coverage.highlightCoverageReport(metadata)

    val bundle = coverage.manager.currentSuitesBundle
    assertNotNull(bundle, "Coverage suite was not opened")
    assertTrue(bundle!!.coverageEngine is JavaCoverageEngine, "Unexpected engine: ${bundle.coverageEngine}")
    assertEquals(1, coverage.manager.activeSuites().size)

    // The tool window view is created and activated through QodanaCoverageToolWindowActivator.
    assertNotNull(CoverageViewManager.getInstance(coverage.project).getView(bundle), "Coverage view was not created")

    // Full report: both covered files are shown in the tool window tree.
    coverage.assertCoverageTree(bundle, """
      -all
       -foo
        FooClass
        -bar
         UncoveredClass
         BarClass
    """.trimIndent())

    coverage.openFileInEditor("src/foo/FooClass.java")
    assertEquals(
      mapOf(3 to LineCoverage.FULL, 5 to LineCoverage.FULL, 9 to LineCoverage.PARTIAL),
      coverage.gutterCoverage("src/foo/FooClass.java")
    )

    coverage.openFileInEditor("src/foo/bar/BarClass.java")
    assertEquals(
      mapOf(3 to LineCoverage.FULL, 5 to LineCoverage.FULL, 9 to LineCoverage.NONE, 13 to LineCoverage.NONE),
      coverage.gutterCoverage("src/foo/bar/BarClass.java")
    )

    coverage.openFileInEditor("src/foo/bar/UncoveredClass.java")
    assertEquals(
      mapOf(3 to LineCoverage.NONE, 5 to LineCoverage.NONE, 8 to LineCoverage.NONE, 11 to LineCoverage.NONE, 14 to LineCoverage.NONE),
      coverage.gutterCoverage("src/foo/bar/UncoveredClass.java")
    )
  }

  @Test
  fun loadsIncrementalCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf(
      JVM_COVERAGE to coverage.coverageArtifact("incrementalSecondStage", "JavaCoverageEngine.ic", JVM_COVERAGE),
      CHANGED_LINES_ARTIFACT_ID to coverage.changedLinesArtifact("incrementalSecondStage"),
    )
    coverage.highlightCoverageReport(metadata)

    val bundle = coverage.manager.currentSuitesBundle
    assertNotNull(bundle, "Coverage suite was not opened")
    assertTrue(bundle!!.coverageEngine is JavaCoverageEngine, "Unexpected engine: ${bundle.coverageEngine}")
    assertEquals(1, coverage.manager.activeSuites().size)

    // The tool window view is created and activated through QodanaCoverageToolWindowActivator.
    assertNotNull(CoverageViewManager.getInstance(coverage.project).getView(bundle), "Coverage view was not created")

    coverage.assertCoverageTree(bundle, """
      -all
       -foo
        FooClass
        -bar
         BarClass
    """.trimIndent())

    coverage.openFileInEditor("src/foo/FooClass.java")
    assertEquals(
      mapOf(5 to LineCoverage.FULL),
      coverage.gutterCoverage("src/foo/FooClass.java")
    )

    coverage.openFileInEditor("src/foo/bar/BarClass.java")
    assertEquals(
      mapOf(9 to LineCoverage.NONE),
      coverage.gutterCoverage("src/foo/bar/BarClass.java")
    )

    coverage.openFileInEditor("src/foo/bar/UncoveredClass.java")
    assertTrue(
      coverage.gutterCoverage("src/foo/bar/UncoveredClass.java").isNullOrEmpty(),
      "The src/foo/bar/UncoveredClass.java should be uncovered"
    )

  }
}
