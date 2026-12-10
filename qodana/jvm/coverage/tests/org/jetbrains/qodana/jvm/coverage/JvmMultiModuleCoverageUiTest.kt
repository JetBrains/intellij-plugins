package org.jetbrains.qodana.jvm.coverage

import com.intellij.coverage.JavaCoverageEngine
import com.intellij.coverage.view.CoverageViewManager
import com.intellij.rt.coverage.data.LineCoverage
import com.intellij.testFramework.IdeaTestUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.lang.JavaVersion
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
class JvmMultiModuleCoverageUiTest {
  private val projectFixture = qodanaCoverageProjectFixture({ QodanaCoverageInspectionFixture.TEST_DATA.resolve("JvmMultiModuleCoverageInspectionTest").resolve("sources") }, jdk = { IdeaTestUtil.getMockJdk(JavaVersion.compose(17)) })
  private val coverage by qodanaCoverageUiFixture(projectFixture, "JvmMultiModuleCoverageInspectionTest")

  @Test
  fun loadsRegularCoverageReport(): Unit = timeoutRunBlocking(timeout = 2.minutes) {
    val metadata = mapOf<String, ReportMetadata>(
      JVM_COVERAGE to coverage.coverageArtifact("regular", "JavaCoverageEngine.ic", JVM_COVERAGE),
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
     -com.example
      -lib
       Library
      -app
       App
    """.trimIndent())

    coverage.openFileInEditor("app/src/main/kotlin/com/example/app/App.kt")
    assertEquals(
      mapOf(5 to LineCoverage.FULL, 7 to LineCoverage.FULL, 12 to LineCoverage.NONE),
      coverage.gutterCoverage("app/src/main/kotlin/com/example/app/App.kt")
    )

    coverage.openFileInEditor("lib/src/main/kotlin/com/example/lib/Library.kt")
    assertEquals(
      mapOf(3 to LineCoverage.FULL, 5 to LineCoverage.FULL, 10 to LineCoverage.NONE),
      coverage.gutterCoverage("lib/src/main/kotlin/com/example/lib/Library.kt")
    )

    coverage.openFileInEditor("app/src/test/kotlin/com/example/app/AppTest.kt")
    assertTrue(
      coverage.gutterCoverage("app/src/test/kotlin/com/example/app/AppTest.kt").isNullOrEmpty(),
      "app/src/test/kotlin/com/example/app/AppTest.kt should not be highlighted"
    )

    coverage.openFileInEditor("lib/src/test/kotlin/com/example/lib/LibraryTest.kt")
    assertTrue(
      coverage.gutterCoverage("lib/src/test/kotlin/com/example/lib/LibraryTest.kt").isNullOrEmpty(),
      "lib/src/test/kotlin/com/example/lib/LibraryTest.kt should not be highlighted"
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

    // Full report: both covered files are shown in the tool window tree.
    coverage.assertCoverageTree(bundle, """
      -all
       -com.example.app
        App
    """.trimIndent())

    coverage.openFileInEditor("app/src/main/kotlin/com/example/app/App.kt")
    assertEquals(
      mapOf(7 to LineCoverage.FULL, 12 to LineCoverage.NONE),
      coverage.gutterCoverage("app/src/main/kotlin/com/example/app/App.kt")
    )

    coverage.openFileInEditor("lib/src/main/kotlin/com/example/lib/Library.kt")
    assertTrue(
      coverage.gutterCoverage("lib/src/main/kotlin/com/example/lib/Library.kt").isNullOrEmpty(),
      "lib/src/main/kotlin/com/example/lib/Library.kt should not be highlighted in incremental report"
    )

    coverage.openFileInEditor("app/src/test/kotlin/com/example/app/AppTest.kt")
    assertTrue(
      coverage.gutterCoverage("app/src/test/kotlin/com/example/app/AppTest.kt").isNullOrEmpty(),
      "app/src/test/kotlin/com/example/app/AppTest.kt should not be highlighted"
    )

    coverage.openFileInEditor("lib/src/test/kotlin/com/example/lib/LibraryTest.kt")
    assertTrue(
      coverage.gutterCoverage("lib/src/test/kotlin/com/example/lib/LibraryTest.kt").isNullOrEmpty(),
      "lib/src/test/kotlin/com/example/lib/LibraryTest.kt should not be highlighted"
    )
  }
}
