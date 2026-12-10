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
class JvmMultiModuleCoverageInspectionTest {
  private val coverage by qodanaCoverageInspectionFixture(projectFixture, "JvmCoverageInspection")

  @Test
  fun regular() {
    coverage.runUnderCover()
    coverage.assertCoverageProjectDataMatchesGolden("JavaCoverageEngine", "JavaCoverageEngine.ic")
    coverage.assertSarifResults()
  }

  @Test
  fun incrementalSecondStage() {
    coverage.runIncrementalAnalysis(QodanaCoverageComputationState.INCREMENTAL_REPORT, SCOPE)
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

    // The scope includes the covered welcome method and the uncovered farewell method.
    private const val SCOPE = """
      {
        "files" : [ {
          "path" : "app/src/main/kotlin/com/example/app/App.kt",
          "added" : [ {
            "firstLine" : 6,
            "count" : 3
          }, {
            "firstLine" : 11,
            "count" : 3
          } ],
          "deleted" : [ ]
        } ]
      }
    """
  }
}
