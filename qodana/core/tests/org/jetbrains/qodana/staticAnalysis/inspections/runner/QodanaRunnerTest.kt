package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.roots.ModuleRootManager
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.registry.Registry
import com.intellij.psi.JavaElementVisitor
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiMethod
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.replaceService
import com.intellij.util.application
import com.jetbrains.qodana.sarif.model.PropertyBag
import com.jetbrains.qodana.sarif.model.Result
import com.jetbrains.qodana.sarif.model.Result.BaselineState
import com.jetbrains.qodana.sarif.model.Run
import kotlinx.coroutines.runBlocking
import org.intellij.lang.annotations.Language
import org.jetbrains.qodana.cloud.api.IjQDCloudClientProvider
import org.jetbrains.qodana.cloud.api.IjQDCloudClientProviderTestImpl
import org.jetbrains.qodana.cloud.api.mockQDCloudHttpClient
import org.jetbrains.qodana.cloud.api.respond
import org.jetbrains.qodana.cloudclient.asSuccess
import org.jetbrains.qodana.cloudclient.qodanaCloudResponse
import org.jetbrains.qodana.respond200PublishReport
import org.jetbrains.qodana.registry.QodanaRegistry.REDUCED_SCOPE_INCLUDE_REMOVED_FILES_ENABLE_KEY
import org.jetbrains.qodana.registry.QodanaRegistry.REVERSE_SCOPED_INCLUDE_UNCHANGED_ENABLE_KEY
import org.jetbrains.qodana.staticAnalysis.QodanaEnvEmpty
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture.Companion.runTest
import org.jetbrains.qodana.staticAnalysis.addQodanaEnvMock
import org.jetbrains.qodana.staticAnalysis.inspections.config.FailureConditions
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaBaseline
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaScriptConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.SkipResultStrategy
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.LoadedProfile
import org.jetbrains.qodana.staticAnalysis.markGenFolderAsGeneratedSources
import org.jetbrains.qodana.staticAnalysis.profile.QODANA_PROMO_ANALYZE_EACH_N_FILE_KEY
import org.jetbrains.qodana.staticAnalysis.profile.QodanaInspectionProfile
import org.jetbrains.qodana.staticAnalysis.profile.QodanaInspectionProfileManager
import org.jetbrains.qodana.staticAnalysis.sarif.QodanaSeverity
import org.jetbrains.qodana.staticAnalysis.sarif.configProfile
import org.jetbrains.qodana.staticAnalysis.script.TEAMCITY_CHANGES_SCRIPT_NAME
import org.jetbrains.qodana.staticAnalysis.script.scoped.COVERAGE_SKIP_COMPUTATION_PROPERTY
import org.jetbrains.qodana.staticAnalysis.script.scoped.REDUCED_SCOPE_PATH
import org.jetbrains.qodana.staticAnalysis.script.scoped.RESULT_PRINTING_SKIPPED
import org.jetbrains.qodana.staticAnalysis.script.scoped.REVERSE_SCOPED_SCRIPT_NAME
import org.jetbrains.qodana.staticAnalysis.script.scoped.SCOPED_BASELINE_PROPERTY
import org.jetbrains.qodana.staticAnalysis.script.scoped.SCOPED_SCRIPT_NAME
import org.jetbrains.qodana.staticAnalysis.script.scoped.SCOPE_ARG
import org.jetbrains.qodana.staticAnalysis.script.scoped.STAGE_ARG
import org.jetbrains.qodana.staticAnalysis.script.scoped.Stage
import org.jetbrains.qodana.staticAnalysis.stat.InspectionDurationsAggregatorService
import org.jetbrains.qodana.staticAnalysis.stat.InspectionProblemsFoundAggregatorService
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.jetbrains.qodana.staticAnalysis.withSystemProperty
import org.jetbrains.qodana.util.QodanaMessageReporter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Assertions.assertLinesMatch
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.jetbrains.qodana.staticAnalysis.sarif.ResultSummaryContributor
import org.jetbrains.qodana.staticAnalysis.sarif.resultSummary

/**
 * See [org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerTestCase] for basic usage.
 *
 * To regenerate the baseline tests, see `regenerate-baseline-tests.sh`.
 */
@TestDataPath($$"$CONTENT_ROOT/core/test-data/QodanaRunnerTest")
@TestApplication
class QodanaRunnerTest {
  // A project per test: the aggregator services and the runtime notifications of the project keep the results of the earlier runs.
  private val projectFixture = qodanaRunnerProjectFixture()
  private val qodana by qodanaRunnerFixture(projectFixture)


  @BeforeEach
  fun setUp() {
    application.replaceService(IjQDCloudClientProvider::class.java, IjQDCloudClientProviderTestImpl(), qodana.testRootDisposable)
    qodana.manager.registerEmbeddedProfilesTestProvider()
  }

  @Test
  fun `testInspection IgnoreResultOfCall`(): Unit = runBlocking {

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `testEmpty profile`(): Unit = runBlocking {

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules(/* none */)
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun testStopThreshold(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        stopThreshold = 1,
      )
    }

    assertThrows<ProcessCanceledException> {
      qodana.runAnalysis()
    }

    qodana.assertNoSarifResults()
    qodana.assertSarifExitCode(1)
  }

  @Test
  fun `testFailThreshold surpassed`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(failureConditions = FailureConditions(FailureConditions.SeverityThresholds(any = 1)))
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("ConstantValue", "IgnoreResultOfCall")
    qodana.assertSarifExitCode(255)
  }

  @Test
  fun `testBaseline, results unchanged`(): Unit = runBlocking {
    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  /**
   * The baseline run reported 2 problems.
   * Since then, all problems have been fixed in the code.
   * Since `includeAbsent` is false, the fixed problems are not reported.
   * This leaves the final report completely empty.
   */
  @Test
  fun `testBaseline, all results absent`(): Unit = runBlocking {
    assertEquals(false, qodana.qodanaConfig.includeAbsent)

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `testBaseline, new results`(): Unit = runBlocking {

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall", "ConstantValue")
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `testBaseline, SARIF only`(): Unit = runBlocking {
    // Since 2022-07-06, the default output format is "SARIF + project structure",
    // which makes setting the system property redundant.
    assertEquals(OutputFormat.SARIF_AND_PROJECT_STRUCTURE, qodana.qodanaConfig.outputFormat)

    withSystemProperty(QODANA_FORMAT, "SARIF_AND_PROJECT_STRUCTURE") {
      assertEquals(OutputFormat.SARIF_AND_PROJECT_STRUCTURE, qodana.qodanaConfig.outputFormat)

      qodana.runAnalysis()

      qodana.assertSarifResults()
      qodana.assertSarifEnabledRules("IgnoreResultOfCall", "ConstantValue")
      assertFalse(qodana.qodanaConfig.resultsStorage.exists())
      qodana.assertInspectionFilesInOutPath(/* none */)
    }
  }

  /** Compared to the baseline, 1 problem has been fixed in the code. */
  @Test
  fun `testBaseline, one result removed`(): Unit = runBlocking {
    assertEquals(false, qodana.qodanaConfig.includeAbsent)

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `inspection names from baseline`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        includeAbsent = true,
      )
    }
    val expected =
      """

        Qodana - Baseline summary
        Analysis results: 1 problem detected
        Grouping problems according to baseline: UNCHANGED: 0, NEW: 0, ABSENT: 1
        --------------------------------------------------------------------------------------
        Name                                                Baseline  Severity  Problems count
        --------------------------------------------------------------------------------------
        Not existing inspection                               ABSENT  Critical               1
        --------------------------------------------------------------------------------------
  
  
      """.trimIndent()
    val commandLinePrinter = CommandLineResultsPrinter(
      inspectionIdToName = QodanaRunner.getInspectionIdToNameMap(mapOf(), qodana.qodanaConfig),
      cliPrinter = { assertLinesMatch(it.lines(), expected.lines())  }
    )

    val results = listOf(
      Result().apply {
        baselineState = BaselineState.ABSENT
        ruleId = "NotExistingId"
        properties = PropertyBag().apply {
          this["qodanaSeverity"] = QodanaSeverity.CRITICAL.toString()
        }
      }
    )

    commandLinePrinter.printResultsWithBaselineState(results, true)
  }

  @Test
  fun `testBaseline, includeAbsent`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        includeAbsent = true,
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `testOld baseline, includeAbsent`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        includeAbsent = true,
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  /** Ensure that the duration of inspections is aggregated by inspection. */
  @Test
  fun testAggregation(): Unit = runBlocking {
    val service = qodana.project.getService(InspectionProblemsFoundAggregatorService::class.java)

    qodana.runAnalysis()

    val (canBeFinalFiles, canBeFinalProblems) = service.getSummaryFor("CanBeFinal")
    assertEquals(1, canBeFinalFiles)
    assertEquals(3, canBeFinalProblems)

    val (constantValueFiles, constantValueProblems) = service.getSummaryFor("ConstantValue")
    assertEquals(2, constantValueFiles)
    assertEquals(3, constantValueProblems)

    val (unusedAssignmentFiles, unusedAssignmentProblems) = service.getSummaryFor("UnusedAssignment")
    assertEquals(2, unusedAssignmentFiles)
    assertEquals(1, unusedAssignmentProblems)
  }

  @Test
  fun `testAggregation with durations`(): Unit = runBlocking {
    val service = qodana.project.getService(InspectionDurationsAggregatorService::class.java)

    qodana.runAnalysis()

    val (canBeFinalFiles, canBeFinalProblems) = service.getSummaryFor("CanBeFinal")
    assertEquals(1, canBeFinalFiles)
    assertEquals(3, canBeFinalProblems)

    val (constantValueFiles, constantValueProblems) = service.getSummaryFor("ConstantValue")
    assertEquals(2, constantValueFiles)
    assertEquals(3, constantValueProblems)

    val (unusedAssignmentFiles, unusedAssignmentProblems) = service.getSummaryFor("UnusedAssignment")
    assertEquals(2, unusedAssignmentFiles)
    assertEquals(1, unusedAssignmentProblems)
  }

  @Test
  fun `testScoped-script`() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(SCOPED_SCRIPT_NAME, mapOf("scope-file" to scope.toString())),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/C.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(COVERAGE_SKIP_COMPUTATION_PROPERTY, "true")
      qodana.runAnalysis()
      qodana.assertSarifResults()
    } finally {
      System.clearProperty(COVERAGE_SKIP_COMPUTATION_PROPERTY)
    }
  }

  @Test
  fun `testScoped-script-with-baseline`() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(SCOPED_SCRIPT_NAME, mapOf("scope-file" to scope.toString())),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        baseline = QodanaBaseline.Local(Path.of("test-module/baseline.sarif.json")),
        includeAbsent = true
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/C.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(COVERAGE_SKIP_COMPUTATION_PROPERTY, "true")
      qodana.runAnalysis()
      qodana.assertSarifResults()
    } finally {
      System.clearProperty(COVERAGE_SKIP_COMPUTATION_PROPERTY)
    }
  }

  @Test
  fun `testScoped-script-second-stage`() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(SCOPED_SCRIPT_NAME, mapOf("scope-file" to scope.toString())),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        includeAbsent = true
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/C.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      System.setProperty(COVERAGE_SKIP_COMPUTATION_PROPERTY, "true")
      qodana.runAnalysis()
      qodana.assertSarifResults()
    } finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
      System.clearProperty(COVERAGE_SKIP_COMPUTATION_PROPERTY)
    }
  }

  private fun Run.isResultOutputSkipped() = this.invocations?.first()?.properties?.get(RESULT_PRINTING_SKIPPED) == true

  private fun runReverseScopedNewStageAnalysis() {
    qodana.runAnalysis()
  }

  @Test
  fun `testReverseScoped-script-new-stage`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.NEW.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/C.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      val scopePath = qodana.qodanaConfig.outPath.resolve("scope")
      System.setProperty(REDUCED_SCOPE_PATH, scopePath.toString())
      runReverseScopedNewStageAnalysis()
      qodana.assertSarifResults()
      // resulting report non empty - decision - continue
      assertEquals(true, qodana.manager.sarifRun.isResultOutputSkipped())
      val expectedScope = qodana.getTestDataPath("scope.json").absolutePathString()
      PlatformTestUtil.assertSameLinesWithFile(expectedScope, scopePath.readText())
    } finally {
      System.clearProperty(REDUCED_SCOPE_PATH)
    }
  }

  @Test
  fun `testReverseScoped-script-new-stage-removed-files`(): Unit = runBlocking {
    Registry.get(REDUCED_SCOPE_INCLUDE_REMOVED_FILES_ENABLE_KEY).setValue(true, qodana.testRootDisposable)
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.NEW.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/C.java",
          "added" : [ ],
          "deleted" : [ {
            "firstLine" : 1,
            "count" : 1
          } ]
        },
        {
          "path" : "test-module/Removed.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      val scopePath = qodana.qodanaConfig.outPath.resolve("scope")
      System.setProperty(REDUCED_SCOPE_PATH, scopePath.toString())
      qodana.runAnalysis()
      qodana.assertSarifResults()
      assertEquals(
        """{"files":[{"path":"test-module/A.java","added":[],"deleted":[]},{"path":"test-module/C.java","added":[],"deleted":[{"firstLine":1,"count":1}]},{"path":"test-module/Removed.java","added":[],"deleted":[]}]}""",
        scopePath.readText(),
      )
    } finally {
      System.clearProperty(REDUCED_SCOPE_PATH)
    }
  }

  @Test
  fun `testReverseScoped-script-new-stage-baseline`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.NEW.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
        baseline = QodanaBaseline.Local(Path.of("test-module/baseline.sarif.json")),
        includeAbsent = true
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/C.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      val scopePath = qodana.qodanaConfig.outPath.resolve("scope")
      System.setProperty(REDUCED_SCOPE_PATH, scopePath.toString())
      runReverseScopedNewStageAnalysis()
      qodana.assertSarifResults()
      // resulting report non empty - decision - continue
      assertEquals(true, qodana.manager.sarifRun.isResultOutputSkipped())
      val expectedScope = qodana.getTestDataPath("scope.json").absolutePathString()
      PlatformTestUtil.assertSameLinesWithFile(expectedScope, scopePath.readText())
    } finally {
      System.clearProperty(REDUCED_SCOPE_PATH)
    }
  }

  @Test
  fun `testReverseScoped-script-new-stage-baseline-matches`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.NEW.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
        baseline = QodanaBaseline.Local(Path.of("test-module/baseline.sarif.json")),
        includeAbsent = true
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/C.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      val scopePath = qodana.qodanaConfig.outPath.resolve("scope")
      System.setProperty(REDUCED_SCOPE_PATH, scopePath.toString())
      runReverseScopedNewStageAnalysis()
      qodana.assertSarifResults()
      // resulting report empty from new results - decision - report
      assertEquals(false, qodana.manager.sarifRun.isResultOutputSkipped())
      // analysis stopped, file doesn't get created
      assertFalse(scopePath.exists())
    } finally {
      System.clearProperty(REDUCED_SCOPE_PATH)
    }
  }

  // new stage had issue in A, old - in A and B, decision - stop
  @Test
  fun `testReverseScoped-script-old-stage`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.OLD.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/B.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      qodana.runAnalysis()
      qodana.assertEmptySarifResults()
      assertEquals(false, qodana.manager.sarifRun.isResultOutputSkipped())
    } finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }

  @Test
  fun `testReverseScoped-script-old-stage-unchanged-results`(): Unit = runBlocking {
    Registry.get(REVERSE_SCOPED_INCLUDE_UNCHANGED_ENABLE_KEY).setValue(true, qodana.testRootDisposable)
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.OLD.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/B.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      qodana.runAnalysis()
      qodana.assertSarifResults()
      assertEquals(mapOf(ResultSummaryContributor.TOTAL_KEY to 0), qodana.manager.sarifRun.resultSummary)
    } finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }


  // new stage had only sanity issue in A, decision - stop
  @Test
  fun `testReverseScoped-script-only-sanity-results-new-stage`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")
    val skipResultStrategy = SkipResultStrategy.ANY
    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.NEW.name
        )),
        skipResultStrategy = skipResultStrategy,
        disableSanityInspections = false,
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/B.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      val scopePath = qodana.qodanaConfig.outPath.resolve("scope")
      System.setProperty(REDUCED_SCOPE_PATH, scopePath.toString())
      runReverseScopedNewStageAnalysis()
      qodana.assertSarifResults()
      assertEquals(false, qodana.manager.sarifRun.isResultOutputSkipped())
      // analysis stopped, file doesn't get created
      assertFalse(scopePath.exists())
    } finally {
      System.clearProperty(REDUCED_SCOPE_PATH)
    }
  }

  // new stage had sanity issue in A and B, issue in B, decision - run in B
  @Test
  fun `testReverseScoped-script-with-sanity-results-new-stage`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.NEW.name
        )),
        skipResultStrategy = SkipResultStrategy.ANY,
        disableSanityInspections = false,
      )
    }

    scope.writeText("""
      {
      "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/B.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      val scopePath = qodana.qodanaConfig.outPath.resolve("scope")
      System.setProperty(REDUCED_SCOPE_PATH, scopePath.toString())
      runReverseScopedNewStageAnalysis()
      qodana.assertSarifResults()
      assertEquals(true, qodana.manager.sarifRun.isResultOutputSkipped())
      val expectedScope = qodana.getTestDataPath("scope.json").absolutePathString()
      PlatformTestUtil.assertSameLinesWithFile(expectedScope, scopePath.readText())
    } finally {
      System.clearProperty(REDUCED_SCOPE_PATH)
    }
  }

  // old stage has difference in sanity results, it should be ignored
  @Test
  fun `testReverseScoped-script-with-sanity-results-old-stage`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.OLD.name
        )),
        skipResultStrategy = SkipResultStrategy.ANY,
        disableSanityInspections = false,
      )
    }

    scope.writeText("""
      {
      "files" : [ {
          "path" : "test-module/B.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      qodana.runAnalysis()
      qodana.assertSarifResults()
    } finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }

  // new stage had issue in A, old - in B, decision - continue
  @Test
  fun `testReverseScoped-script-old-stage-less-results`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.OLD.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/B.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      qodana.runAnalysis()
      qodana.assertSarifResults()
      assertEquals(true, qodana.manager.sarifRun.isResultOutputSkipped())
    } finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }

  // new stage had issue in A, old - in B, but A in baseline - decision - stop
  @Test
  fun `testReverseScoped-script-old-stage-less-results-baseline`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.OLD.name
        )),
        baseline = QodanaBaseline.Local(Path.of("test-module/baseline.sarif.json")),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/B.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      qodana.runAnalysis()
      qodana.assertSarifResults()
      assertEquals(false, qodana.manager.sarifRun.isResultOutputSkipped())
    } finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }

  @Test
  fun `testReverseScoped-script-fixes-stage`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.FIXES.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.NEVER,
        fixesStrategy = FixesStrategy.APPLY
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/C.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      qodana.runAnalysis()
      qodana.assertSarifResults()
      assertEquals(false, qodana.manager.sarifRun.isResultOutputSkipped())
    } finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }

  @Test
  fun `testReverseScoped-script-old-stage-read-properties`(): Unit = runBlocking {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to Stage.OLD.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.NEVER,
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        },
        {
          "path" : "test-module/B.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      assertDoesNotThrow { qodana.runAnalysis() }
      qodana.assertSarifResults()
    } finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }

  @Test
  fun `testTeamcity-changes`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(TEAMCITY_CHANGES_SCRIPT_NAME),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
      )
    }

    qodana.qodanaConfig.projectPath.resolve("teamcity-changes.txt").writeText("""
      test-module/A.java:CHANGED:hash
      test-module/C.java:REMOVED:hash
    """.trimIndent())

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun `testTeamcity-changes-with-baseline`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(TEAMCITY_CHANGES_SCRIPT_NAME),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        baseline = QodanaBaseline.Local(Path.of("test-module/baseline.sarif.json")),
        includeAbsent = true
      )
    }

    qodana.qodanaConfig.projectPath.resolve("teamcity-changes.txt").writeText("""
      test-module/A.java:CHANGED:hash
      test-module/C.java:REMOVED:hash
    """.trimIndent())

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun `testTeamcity-changes-with-baseline-2`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(TEAMCITY_CHANGES_SCRIPT_NAME),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        baseline = QodanaBaseline.Local(Path.of("test-module/baseline.sarif.json")),
        includeAbsent = true
      )
    }

    qodana.qodanaConfig.projectPath.resolve("teamcity-changes.txt").writeText("""
      test-module/A.java:CHANGED:hash
      test-module/C.java:REMOVED:hash
      test-module/D.java:CHANGED:hash
    """.trimIndent())

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun `testTeamcity-changes, custom location`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(TEAMCITY_CHANGES_SCRIPT_NAME, mapOf("path" to "test-module/teamcity-changes.txt")),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun `testBaseline, failThreshold reached`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      assertEquals(false, it.includeAbsent)
      it.copy(failureConditions = FailureConditions(FailureConditions.SeverityThresholds(any = 1)))
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(0) // 1 new problem, the threshold is 1
  }

  @Test
  fun `testBaseline, failThreshold surpassed`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      assertEquals(false, it.includeAbsent)
      it.copy(failureConditions = FailureConditions(FailureConditions.SeverityThresholds(any = 1)))
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(255) // 2 new problems, the threshold is 1
  }

  @Test
  fun `testBaseline, includeAbsent, failThreshold reached`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        failureConditions = FailureConditions(FailureConditions.SeverityThresholds(any = 1)),
        includeAbsent = true,
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(0) // 1 absent and 2 new problems, the threshold is thus reached
  }

  @Test
  fun `testBaseline, includeAbsent, failThreshold surpassed`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        failureConditions = FailureConditions(FailureConditions.SeverityThresholds(any = 1)),
        includeAbsent = true,
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertSarifExitCode(255) // 1 absent and 2 new problems, the threshold is thus surpassed
  }

  @Test
  fun `testInclude inspection everywhere`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        include = listOf(InspectScope("ConstantValue")),
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("ConstantValue", "IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `testExclude inspection everywhere`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        exclude = listOf(InspectScope("ConstantValue")),
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
  }

  @Test
  fun `testInclude inspection for single file`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        include = listOf(InspectScope("ConstantValue", paths = listOf("test-module/B.java"))),
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifSummary(
      // The ConstantCondition is only reported for B.java, not for A.java.
      "test-module/A.java:7:5: Result of 'A.unusedResult()' is ignored",
      "test-module/A.java:8:5: Result of 'A.unusedResult()' is ignored",
      "test-module/B.java:4:9: Condition '1 == 1' is always 'true'",
      "test-module/B.java:7:5: Result of 'B.unusedResult()' is ignored",
      "test-module/B.java:8:5: Result of 'B.unusedResult()' is ignored",
    )
    qodana.assertSarifEnabledRules("ConstantValue", "IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `testExclude inspection for single file`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(exclude = listOf(InspectScope("IgnoreResultOfCall", paths = listOf("test-module/B.java"))))
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifSummary(
      "test-module/A.java:4:9: Condition '1 == 1' is always 'true'",
      "test-module/A.java:7:5: Result of 'A.unusedResult()' is ignored",
      "test-module/A.java:8:5: Result of 'A.unusedResult()' is ignored",
      "test-module/B.java:4:9: Condition '1 == 1' is always 'true'",
      // No IgnoreResultOfCall for B.java.
    )
    qodana.assertSarifEnabledRules("ConstantValue", "IgnoreResultOfCall")
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `testInspect_sh output format`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        exclude = listOf(InspectScope("ConstantValue")),
        resultsStorage = qodana.outputBasePath,
        outputFormat = OutputFormat.INSPECT_SH_FORMAT
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
  }

  @Test
  fun `testDefault output format`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      assertEquals(OutputFormat.SARIF_AND_PROJECT_STRUCTURE, it.outputFormat)
      it.copy(
        exclude = listOf(InspectScope("ConstantValue")),
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifEnabledRules("IgnoreResultOfCall")
    qodana.assertInspectionFilesInOutPath(/* none */)
  }

  @Test
  @Disabled("Memory leak due to keeping ref from Registrar to SSbasedInspection")
  fun `testSingle SSbasedInspection`(): Unit = runBlocking {
    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun `profile name reporting into sarif`(): Unit = runTest {
    val testData = listOf(
      Pair("empty", "empty"),
      Pair("qodana.starter", "starter"),
      Pair("qodana.recommended", "recommended"),
      Pair("qodana.single:ConstantValue", "single"),
      Pair("", "absent"),
      Pair("foobar", "other"),
    )
    for ((profileName, expectedName) in testData) {
      val profile = LoadedProfile(
        QodanaInspectionProfile.newWithEnabledByDefaultTools(profileName, QodanaInspectionProfileManager.getInstance(qodana.project)),
        profileName,
        "")
      assertEquals(
        expectedName,
        configProfile(profile).second
      )
    }
  }

  @Test
  fun `profile path reporting into sarif`(): Unit = runTest {
    val testData = listOf(
      Pair("", "absent"),
      Pair("/foo/bar", "path"),
    )
    for ((profilePath, expectedName) in testData) {
      val inspectionProfile = QodanaInspectionProfile.newWithEnabledByDefaultTools("", QodanaInspectionProfileManager.getInstance(qodana.project))
      val profile = LoadedProfile(inspectionProfile, "", profilePath)
      assertEquals(
        expectedName,
        configProfile(profile).second
      )
    }
  }

  @Test
  fun `testSanity same inspections in main and sanity profile`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        disableSanityInspections = false
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun `testSanity one inspection is present only in sanity profile`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        disableSanityInspections = false
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun `testSanity should not trigger failOnError`() {
    qodana.updateQodanaConfig {
      it.copy(
        disableSanityInspections = false,
        failOnErrorNotification = true,
        moduleSuspendThreshold = 2
      )
    }

    qodana.runAnalysis()

    val run = qodana.manager.sarifRun
    assertEquals(ExitStatus(0, null, true), run.firstExitStatus)
    val notifications = run.invocations.orEmpty()
      .flatMap { it.toolExecutionNotifications.orEmpty() }
    assertEquals(1, notifications.size)
  }

  @Test
  fun `testSanity no notification if sanity threshold not reached`() {
    qodana.updateQodanaConfig {
      it.copy(
        disableSanityInspections = false,
        failOnErrorNotification = true
      )
    }

    qodana.runAnalysis()

    val notifications = qodana.manager.sarifRun.invocations.orEmpty()
      .flatMap { it.toolExecutionNotifications.orEmpty() }
    assertEquals(0, notifications.size)
  }

  @Test
  fun `testPromo same inspections in main and promo profile`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        runPromoInspections = true,
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun `testPromo one inspection is present only in promo profile`(): Unit = runBlocking {
    val messageReporter = object : QodanaMessageReporter by QodanaMessageReporter.EMPTY {
      var nameFound = false
      var idFound = false

      override fun reportMessage(minVerboseLevel: Int, message: String?) = when {
        message == null -> Unit
        "Result of method call ignored" in message -> nameFound = true
        "IgnoreResultOfCall" in message -> idFound = true
        else -> Unit
      }
    }
    qodana.updateQodanaConfig {
      it.copy(
        runPromoInspections = true,
      )
    }

    PlatformTestUtil.withSystemProperty<Nothing>(QODANA_PROMO_ANALYZE_EACH_N_FILE_KEY, "1") {
      qodana.manager.runAnalysis(qodana.project, messageReporter)
    }

    qodana.assertSarifResults()
    Assertions.assertTrue(messageReporter.nameFound, "Inspection Name should have been printed")
    Assertions.assertFalse(messageReporter.idFound, "Inspection ID should NOT have been printed")
  }

  @Test
  fun `testExclude folders in project model`(): Unit = runBlocking {
    val rootManager = ModuleRootManager.getInstance(qodana.module).modifiableModel
    val contentRoot = rootManager.contentEntries[0]
    contentRoot.addExcludeFolder(contentRoot.url + "/dir")
    edtWriteAction { rootManager.commit() }

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun testIncludeExcludeWithNonEmptyProfile(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        exclude = listOf(InspectScope("All")),
        include = listOf(InspectScope("ConstantValue", paths = listOf("test-module/A.java")))
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun `testSeverityThreshold reached`() {
    qodana.updateQodanaConfig {

      it.copy(failureConditions = FailureConditions(FailureConditions.SeverityThresholds(high = 3)))
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifExitCode(0)
  }

  @Test
  fun `testSeverityThreshold surpassed`() {
    qodana.updateQodanaConfig {
      it.copy(failureConditions = FailureConditions(FailureConditions.SeverityThresholds(high = 2)))
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertSarifExitCode(255)
  }

  @Test
  fun `testDo not analyze generated code`(): Unit = runBlocking {
    markGenFolderAsGeneratedSources(qodana.module)

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun `testOpenInIde json generated after publishing`(): Unit = runBlocking {
    addQodanaEnvMock(qodana.testRootDisposable, object : QodanaEnvEmpty() {
      override val QODANA_ENDPOINT by value("https://host-url")
      override val QODANA_TOKEN by value("token")

      override val QODANA_BRANCH by value("branch")
      override val QODANA_REVISION by value("revision")
      override val QODANA_REMOTE_URL by value("https://remote-url")
      override val QODANA_REPO_URL by value("https://repo-url")
    })
    mockQDCloudHttpClient.apply {
      respond200PublishReport(
        host = "https://host-url",
        projectId = "TEST_PROJECT_ID",
        reportId = "TEST_REPORT_ID"
      )
      respond("projects") {
        @Language("JSON")
        val response = """
          {
            "id": "TEST_PROJECT_ID",
            "organizationId": "TEST_ORGANIZATION_ID",
            "name": "test-project"
          }
        """.trimIndent()
        qodanaCloudResponse {
          response
        }
      }
    }

    val projectApi = obtainQodanaCloudProjectApi()?.asSuccess()
    assertNotNull(projectApi)

    qodana.manager.setQodanaCloudProjectApi(projectApi)

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertOpenInIdeJson()
  }

  @Test
  fun `testOpenInIde json generated after publishing no endpoint`(): Unit = runBlocking {
    addQodanaEnvMock(qodana.testRootDisposable, object : QodanaEnvEmpty() {
      override val QODANA_TOKEN by value("token")

      override val QODANA_BRANCH by value("branch")
      override val QODANA_REVISION by value("revision")
      override val QODANA_REMOTE_URL by value("https://remote-url")
      override val QODANA_REPO_URL by value("https://repo-url")
    })
    mockQDCloudHttpClient.apply {
      respond200PublishReport(
        host = "https://qodana.cloud",
        projectId = "TEST_PROJECT_ID",
        reportId = "TEST_REPORT_ID"
      )
      respond("projects") {
        @Language("JSON")
        val response = """
          {
            "id": "TEST_PROJECT_ID",
            "organizationId": "TEST_ORGANIZATION_ID",
            "name": "test-project"
          }
        """.trimIndent()
        qodanaCloudResponse {
          response
        }
      }
    }

    val projectApi = obtainQodanaCloudProjectApi()?.asSuccess()
    assertNotNull(projectApi)

    qodana.manager.setQodanaCloudProjectApi(projectApi)

    qodana.runAnalysis()

    qodana.assertSarifResults()
    qodana.assertOpenInIdeJson()
  }

  // Why? - in case of empty range the editor artificially sets the range to 1, so we should do it too, see QD-8624
  @Test
  fun `testInspection with zero range not at file start has length in sarif`(): Unit = runBlocking {
    val tool = EmptyRangeNotAtStartTool()
    qodana.registerTool(tool)
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:${tool.shortName}"),
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  // Why? - to register "whole file" problem one can either register problem with range == text.length or with a zero range at the start
  // Why the second option exists if the first one is available? Because sometimes PsiFile.range < text.length :c, so you can't rely on first one
  @Test
  fun `testInspection with zero range at file start no region in sarif`(): Unit = runBlocking {
    val tool = EmptyRangeAtStartTool()
    qodana.registerTool(tool)
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:${tool.shortName}"),
      )
    }

    qodana.runAnalysis()

    qodana.assertSarifResults()
  }

  @Test
  fun `testProfile yaml syntax in qodana yaml`(): Unit = runBlocking {
    qodana.runAnalysis()

    qodana.assertSarifEnabledRules("ConstantValue", "IgnoreResultOfCall")
    qodana.assertSarifResults()
  }

}

private class EmptyRangeNotAtStartTool : LocalInspectionTool() {
  override fun getGroupDisplayName(): String = "TestGroup"

  override fun getShortName(): String = "QdTestEmptyRangeNotAtStart"

  override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor =
    object : JavaElementVisitor() {
      override fun visitMethod(method: PsiMethod) {
        holder.registerProblem(method, TextRange(0, 0), "Empty range")
      }
    }
}

private class EmptyRangeAtStartTool : LocalInspectionTool() {
  override fun getGroupDisplayName(): String = "TestGroup"

  override fun getShortName(): String = "QdTestEmptyRangeAtStart"

  override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor =
    object : JavaElementVisitor() {
      override fun visitClass(aClass: PsiClass) {
        holder.registerProblem(aClass, TextRange(0, 0), "Empty range")
      }
    }
}
