package org.jetbrains.qodana.jvm.coverage

import com.intellij.testFramework.IdeaTestUtil
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.lang.JavaVersion
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageInspectionFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageProjectFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverageData.QodanaCoverageComputationState
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

@TestApplication
class JvmCoverageInspectionTest {
  private val coverage by qodanaCoverageInspectionFixture(projectFixture, "JvmCoverageInspection")

  @Test
  fun execWithProblemReport() {
    coverage.runUnderCover()
    coverage.assertCoverageProjectDataMatchesGolden("JavaCoverageEngine", "JavaCoverageEngine.ic")
    coverage.assertSarifResults()
  }

  @Test
  fun coverageFromCustomLocation() {
    coverage.runUnderCoverDataInSources()
    coverage.assertSarifResults()
  }

  @Test
  fun coverageFromCustomLocationXml() {
    coverage.runUnderCoverDataInSources()
    coverage.assertSarifResults()
  }

  @Test
  fun icWithProblemReport() {
    coverage.runUnderCover()
    coverage.assertCoverageProjectDataMatchesGolden("JavaCoverageEngine", "JavaCoverageEngine.ic")
    coverage.assertSarifResults()
  }

  @Test
  fun xmlWithProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
  }

  @Test
  fun xmlPartsWithProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
  }

  @Test
  fun anonymousClassWithProblemReport() {
    coverage.runUnderCover()
    coverage.assertCoverageProjectDataMatchesGolden("JavaCoverageEngine", "JavaCoverageEngine.ic")
    coverage.assertSarifResults()
  }

  @Test
  fun execWithoutProblemReport() {
    coverage.runUnderCover()
    coverage.assertCoverageProjectDataMatchesGolden("JavaCoverageEngine", "JavaCoverageEngine.ic")
    coverage.assertChangedLines(mapOf())
    coverage.assertSarifResults()
  }

  @Test
  fun icWithoutProblemReport() {
    coverage.runUnderCover()
    coverage.assertCoverageProjectDataMatchesGolden("JavaCoverageEngine", "JavaCoverageEngine.ic")
    coverage.assertChangedLines(mapOf())
    coverage.assertSarifResults()
  }

  @Test
  fun xmlWithoutProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
  }

  @Test
  fun xmlPartsWithoutProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
  }

  @Test
  fun anonymousClassWithoutProblemReport() {
    coverage.runUnderCover()
    coverage.assertCoverageProjectDataMatchesGolden("JavaCoverageEngine", "JavaCoverageEngine.ic")
    coverage.assertSarifResults()
  }

  @Test
  fun warnMissingCoverage() {
    coverage.runUnderCover("inspection-profile.xml")
    coverage.assertSarifResults()
  }

  @Test
  fun incrementalFirstStage() {
    coverage.runIncrementalAnalysis(QodanaCoverageComputationState.SKIP_COMPUTE, SCOPE)
    coverage.assertSarifResults()
  }

  @Test
  fun incrementalSecondStage() {
    coverage.runIncrementalAnalysis(QodanaCoverageComputationState.INCREMENTAL_REPORT, SCOPE)
    coverage.assertChangedLines(mapOf(
      "src/foo/FooClass.java" to setOf(4, 5, 6),
      "src/foo/bar/BarClass.java" to setOf(8, 9, 10),
    ))
    coverage.assertChangedLinesMatchesGolden()
    coverage.assertCoverageProjectDataMatchesGolden("JavaCoverageEngine", "JavaCoverageEngine.ic")
    coverage.assertSarifResults()
  }

  @Test
  fun incrementalSecondStageWithoutProblemReport() {
    coverage.runIncrementalAnalysis(QodanaCoverageComputationState.INCREMENTAL_REPORT, SCOPE)
    assertFalse(coverage.qodanaConfig.coverage.reportProblems)
    coverage.assertNoCoverageProblems()
    coverage.assertSarifResults()
  }

  private companion object {
    private val projectFixture = qodanaCoverageProjectFixture(jdk = { IdeaTestUtil.getMockJdk(JavaVersion.compose(17)) })

    // The scope includes covered method1 and uncovered method4 lines.
    private const val SCOPE = """
      {
        "files" : [
          {
            "path" : "src/foo/FooClass.java",
            "added" : [ {
              "firstLine" : 4,
              "count" : 3
            } ],
            "deleted" : [ ]
          },
          {
            "path" : "src/foo/bar/BarClass.java",
            "added" : [ {
              "firstLine" : 8,
              "count" : 3
            } ],
            "deleted" : [ ]
          }
        ]
      }
    """
  }
}
