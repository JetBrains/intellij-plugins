package org.jetbrains.qodana.js

import com.intellij.coverage.CoverageEngine
import com.intellij.coverage.CoverageFileProvider
import com.intellij.coverage.CoverageRunner
import com.intellij.javascript.testing.coverage.jest.JestCoverageEngine
import com.intellij.rt.coverage.util.ProjectDataLoader
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageInspectionFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageProjectFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.remapCoverageFromCloud
import org.jetbrains.qodana.staticAnalysis.inspections.coverageData.QodanaCoverageComputationState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path

@TestApplication
class JsCoverageInspectionTest {
  private val coverage by qodanaCoverageInspectionFixture(projectFixture, "JsCoverageInspection")
  private val dummyProvider: CoverageFileProvider = object : CoverageFileProvider {
    override fun getCoverageDataFilePath() = ""

    override fun ensureFileExists(): Boolean = true

    override fun isValid(): Boolean = true
  }

  @Test
  fun jest() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertChangedLines(mapOf())
    coverage.assertCoverageProjectDataMatchesGolden("JestCoverageEngine", "JestCoverageEngine.info")

    val engine = CoverageEngine.EP_NAME.findExtensionOrFail(JestCoverageEngine::class.java)
    val path = coverage.qodanaConfig.coverage.coveragePath.resolve("JestCoverageEngine")
    val coverageRunner = CoverageRunner.getInstanceById(JestCoverageEngine.ID)!!
    val data = ProjectDataLoader.load(path.toFile())
    val projectDir = coverage.qodanaConfig.projectPath
    // assert that prefix was removed before storing the data
    assertFalse(data.classes.any { Path.of(it.key).startsWith(projectDir) })
    val suite = engine.createCoverageSuite("test", coverage.project, coverageRunner, dummyProvider, -1)!!
    val bundle = remapCoverageFromCloud(suite, data, emptyMap())
    val coverageData = bundle?.coverageData
    assertNotNull(coverageData)
    assertEquals(2, coverageData!!.classes.entries.size)
    // assert that prefix was restored and bundle was correctly built
    assertTrue(coverageData.classes.all { Path.of(it.key).startsWith(projectDir) })
  }

  @Test
  fun jsWithoutProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertCoverageProjectDataMatchesGolden("JestCoverageEngine", "JestCoverageEngine.info")
  }

  @Test
  fun jsWithProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertCoverageProjectDataMatchesGolden("JestCoverageEngine", "JestCoverageEngine.info")
  }

  @Test
  fun coverageFromCustomLocation() {
    coverage.runUnderCoverDataInSources()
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
    coverage.assertCoverageProjectDataMatchesGolden("JestCoverageEngine", "JestCoverageEngine.info")
    coverage.assertChangedLinesMatchesGolden()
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
    private val projectFixture = qodanaCoverageProjectFixture()

    // baz() and the BarCls constructor have no covered lines in lcov.info.
    private const val SCOPE = """
      {
        "files" : [ {
          "path" : "FooCls.ts",
          "added" : [
            {
              "firstLine" : 19,
              "count" : 3
            },
            {
              "firstLine" : 26,
              "count" : 8
            },
            {
              "firstLine" : 58,
              "count" : 8
            }
          ],
          "deleted" : [ ]
        } ]
      }
    """
  }
}
