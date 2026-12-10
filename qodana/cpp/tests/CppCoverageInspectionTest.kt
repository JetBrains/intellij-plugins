package org.jetbrains.qodana.cpp

import com.intellij.codeInspection.InspectionEP
import com.intellij.coverage.CoverageEngine
import com.intellij.coverage.CoverageFileProvider
import com.intellij.coverage.CoverageRunner
import com.intellij.ide.starter.extended.allure.Subsystems
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.extensions.DefaultPluginDescriptor
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.util.io.toCanonicalPath
import com.intellij.rt.coverage.util.ProjectDataLoader
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.replaceService
import com.jetbrains.cidr.cpp.execution.coverage.CMakeCoverageEngine
import com.jetbrains.cidr.execution.coverage.CidrCoverageSettings
import com.jetbrains.cidr.execution.coverage.CidrCoverageSuite
import com.jetbrains.cidr.execution.coverage.gcov.GCovCoverageRunner
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.PRINTED_EXCEPTION_LIMIT
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageLoadingListener
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageInspectionFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageProjectFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.remapCoverageFromCloud
import org.jetbrains.qodana.staticAnalysis.inspections.coverageData.QodanaCoverageComputationState
import org.jetbrains.qodana.staticAnalysis.testFramework.reinstantiateInspectionRelatedServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path

@Subsystems.Qodana
@TestApplication
class CppCoverageInspectionTest {
  private val coverage by qodanaCoverageInspectionFixture(projectFixture, INSPECTION_NAME)
  private val dummyProvider = object : CoverageFileProvider {
    override fun getCoverageDataFilePath() = ""

    override fun ensureFileExists(): Boolean = true

    override fun isValid(): Boolean = true
  }

  @BeforeEach
  fun setUp() {
    registerCoverageExtensions()
    ApplicationManager.getApplication().replaceService(
      CidrCoverageSettings::class.java,
      CidrCoverageSettings(),
      coverage.testRootDisposable,
    )
  }

  private fun registerCoverageExtensions() {
    val tool = CppCoverageInspection()
    val inspection = InspectionEP(
      tool.javaClass.canonicalName,
      DefaultPluginDescriptor(PluginId.getId("qodanaCppCoverageTest"), javaClass.classLoader),
    ).apply {
      shortName = INSPECTION_NAME
      displayName = "C++ coverage"
      groupDisplayName = "Coverage"
      level = "WARNING"
      enabledByDefault = true
      implementationClass = tool.javaClass.canonicalName
    }
    InspectionEP.GLOBAL_INSPECTION.point.registerExtension(inspection, coverage.testRootDisposable)
    CoverageEngine.EP_NAME.point.registerExtension(CMakeCoverageEngine(), coverage.testRootDisposable)
    CoverageRunner.EP_NAME.point.registerExtension(GCovCoverageRunner(), coverage.testRootDisposable)
    reinstantiateInspectionRelatedServices(coverage.project, coverage.testRootDisposable)
  }

  @Test
  @Suppress("IO_FILE_USAGE")
  fun cpp() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertChangedLines(mapOf())
    coverage.assertCoverageProjectDataMatchesGolden(ENGINE_NAME, GOLDEN_FILE_NAME)

    val engine = CoverageEngine.EP_NAME.findExtensionOrFail(CMakeCoverageEngine::class.java)
    val path = coverage.qodanaConfig.coverage.coveragePath.resolve(ENGINE_NAME)
    val coverageRunner = CoverageRunner.getInstanceById(GCovCoverageRunner.ID)!!
    val data = ProjectDataLoader.load(path.toFile())
    val projectDir = coverage.qodanaConfig.projectPath
    assertFalse(data.classes.any { Path.of(it.key).startsWith(projectDir) })

    val suite = CidrCoverageSuite(engine, "test", coverage.project, coverageRunner, dummyProvider, -1)
    val coverageData = remapCoverageFromCloud(suite, data, emptyMap())?.coverageData
    assertNotNull(coverageData)
    assertEquals(1, coverageData!!.classes.entries.size)
    assertTrue(coverageData.classes.all { Path.of(it.key).startsWith(projectDir) })
  }

  @Test
  fun coverageInfoWithProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertCoverageProjectDataMatchesGolden(ENGINE_NAME, GOLDEN_FILE_NAME)
  }

  @Test
  fun coverageFromCustomLocation() {
    coverage.runUnderCoverDataInSources()
    coverage.assertSarifResults()
  }

  @Test
  fun coverageInfoWithoutProblemReport() {
    coverage.runUnderCover()
    coverage.assertSarifResults()
    coverage.assertCoverageProjectDataMatchesGolden(ENGINE_NAME, GOLDEN_FILE_NAME)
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
    coverage.assertChangedLines(mapOf("main.cpp" to (1..6).toSet()))
    coverage.assertCoverageProjectDataMatchesGolden(ENGINE_NAME, GOLDEN_FILE_NAME)
    coverage.assertSarifResults()
  }

  @Test
  fun incrementalSecondStageWithoutProblemReport() {
    coverage.runIncrementalAnalysis(QodanaCoverageComputationState.INCREMENTAL_REPORT, SCOPE)
    assertFalse(coverage.qodanaConfig.coverage.reportProblems)
    coverage.assertNoCoverageProblems()
    coverage.assertSarifResults()
  }

  @Test
  fun invalidCoverageFileWithOneError() {
    val stdErr = runTestWithStderrCaptured {
      coverage.runUnderCover()
    }
    val expectedError = "The coverage data from $coverageFilePath may be loaded incorrectly because of: $INVALID_LINE_ERROR"
    assertEquals(1, expectedError.toRegex().findAll(stdErr).count())
  }

  @Test
  fun invalidCoverageFileWithMultipleErrors() {
    val stdErr = runTestWithStderrCaptured {
      coverage.runUnderCover()
    }
    val expectedError = "The coverage data from $coverageFilePath may be loaded incorrectly because of:"
    assertEquals(PRINTED_EXCEPTION_LIMIT, expectedError.toRegex().findAll(stdErr).count())

    val limitError = QodanaCoverageLoadingListener.buildTooManyErrorMessage(coverageFilePath)
    assertEquals(1, limitError.toRegex().findAll(stdErr).count())
  }

  private val coverageFilePath: String
    get() = coverage.getTestDataPath("coverage/coverage.gcov").toCanonicalPath()

  private fun runTestWithStderrCaptured(action: () -> Unit): String {
    val oldStdErr = System.err
    return ByteArrayOutputStream().use { stream ->
      try {
        BufferedOutputStream(stream).use { bufferedStream ->
          System.setErr(PrintStream(bufferedStream))
          action()
          bufferedStream.flush()
        }
      }
      finally {
        System.setErr(oldStdErr)
      }
      stream.toString()
    }
  }

  private companion object {
    private val projectFixture = qodanaCoverageProjectFixture({ QodanaCoverageInspectionFixture.TEST_DATA.resolve("CppCoverageDiscoveryTest/project") })

    private const val INSPECTION_NAME = "CppCoverageInspection"
    private const val ENGINE_NAME = "CMakeCoverageEngine"
    private const val GOLDEN_FILE_NAME = "CMakeCoverageEngine.gcov"
    private const val INVALID_LINE_ERROR = "Unrecognized line in .gcov file: invalid coverage line"

    private const val SCOPE = """
      {
        "files" : [ {
          "path" : "main.cpp",
          "added" : [ {
            "firstLine" : 1,
            "count" : 6
          } ],
          "deleted" : [ ]
        } ]
      }
    """
  }
}
