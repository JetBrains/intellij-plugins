package org.jetbrains.qodana.python.coverage

import com.intellij.coverage.CoverageEngine
import com.intellij.coverage.CoverageFileProvider
import com.intellij.coverage.CoverageRunner
import com.intellij.python.pro.coverage.PyCoverageEngine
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
class PyCoverageInspectionTest {
  private val coverage by qodanaCoverageInspectionFixture(projectFixture, "PyCoverageInspection")
  private val dummyProvider: CoverageFileProvider = object : CoverageFileProvider {
    override fun getCoverageDataFilePath() = ""

    override fun ensureFileExists(): Boolean = true

    override fun isValid(): Boolean = true
  }

  @Test
  fun py() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertChangedLines(mapOf())
    coverage.assertCoverageProjectDataMatchesGolden("PyCoverageEngine", "PyCoverageEngine.xml")

    val engine = CoverageEngine.EP_NAME.findExtensionOrFail(PyCoverageEngine::class.java)
    val path = coverage.qodanaConfig.coverage.coveragePath.resolve("PyCoverageEngine")
    val coverageRunner = CoverageRunner.getInstanceById("coverage.py")!!
    val data = ProjectDataLoader.load(path.toFile())
    val projectDir = coverage.qodanaConfig.projectPath
    // assert that prefix was removed before storing the data
    assertFalse(data.classes.any { Path.of(it.key).startsWith(projectDir) })
    val suite = engine.createCoverageSuite("test", coverage.project, coverageRunner, dummyProvider, -1)
    val bundle = remapCoverageFromCloud(suite, data, emptyMap())
    val coverageData = bundle?.coverageData
    assertNotNull(coverageData)
    assertEquals(3, coverageData!!.classes.entries.size)
    // assert that prefix was restored and bundle was correctly built
    assertTrue(coverageData.classes.all { Path.of(it.key).startsWith(projectDir) })
  }

  @Test
  fun coverageInfoWithoutProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertCoverageProjectDataMatchesGolden("PyCoverageEngine", "PyCoverageEngine.xml")
  }

  @Test
  fun coverageInfoWithProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertCoverageProjectDataMatchesGolden("PyCoverageEngine", "PyCoverageEngine.xml")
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
    coverage.assertChangedLines(mapOf("src/FooCls.py" to (20..27).toSet()))
    coverage.assertCoverageProjectDataMatchesGolden("PyCoverageEngine", "PyCoverageEngine.xml")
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

    // The scope includes covered and uncovered lines from baz().
    private const val SCOPE = """
      {
        "files" : [ {
          "path" : "src/FooCls.py",
          "added" : [ {
            "firstLine" : 20,
            "count" : 8
          } ],
          "deleted" : [ ]
        } ]
      }
    """
  }
}
