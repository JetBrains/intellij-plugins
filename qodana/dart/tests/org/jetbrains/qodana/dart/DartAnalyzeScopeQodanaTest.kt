package org.jetbrains.qodana.dart

import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.qodana.sarif.model.Level
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaScriptConfig
import org.jetbrains.qodana.staticAnalysis.script.scoped.COVERAGE_SKIP_COMPUTATION_PROPERTY
import org.jetbrains.qodana.staticAnalysis.script.scoped.SCOPED_SCRIPT_NAME
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.writeText

@TestApplication
internal class DartAnalyzeScopeQodanaTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val dart by dartAnalyzeQodanaFixture(
    projectFixture,
    testDataBasePath = { testClass, testName -> Path.of(testClass.simpleName, testDataDirectory(testName)) },
    projectSourcePath = ::projectSourcePath,
    analyzeResponses = ::analyzeResponses,
  )
  private val qodana get() = dart.qodana

  private fun testDataDirectory(testName: String): String = when (testName) {
    "does not report diagnostics from an excluded Dart directory" -> "excludedDirectory"
    "does not report diagnostics from an excluded Dart file" -> "excludedFile"
    "reports a Dart diagnostic through SARIF" -> "diagnostics"
    "reports only changes limited by incremental scope" -> "incrementalScope"
    "reports diagnostics from root analysis options through SARIF" -> "rootDiagnostics"
    else -> testName
  }

  private fun projectSourcePath(qodana: QodanaRunnerFixture): Path = when (qodana.testName) {
    "reports diagnostics only from the selected directory",
    "does not report diagnostics from an excluded Dart file",
    "does not report diagnostics from an excluded Dart directory",
    "reports diagnostics only from explicitly included files" -> qodana.testData.resolve("dart-analyze/mini-monorepo")
    "reports diagnostics from root analysis options through SARIF" -> qodana.testData.resolve(qodana.testDataBasePath).resolve("sources/test-module")
    else -> qodana.testData.resolve("dart-analyze/project")
  }

  private fun analyzeResponses(qodana: QodanaRunnerFixture): Map<String, RecordedDartAnalyzeResponse> = mapOf(
    "" to readDartAnalyzeTestData(
      when {
        projectSourcePath(qodana).endsWith("mini-monorepo") -> "monorepo-root.json"
        qodana.testName == "reports only changes limited by incremental scope" -> "single-with-changed-file.json"
        qodana.testName == "reports diagnostics from root analysis options through SARIF" -> "root-diagnostics.json"
        else -> "single-uncategorized.json"
      },
    ),
  )

  @Test
  fun `reports a Dart diagnostic through SARIF`() {
    qodana.runAnalysis()

    assertEquals(3, qodana.manager.sarifRun.results.size)
    qodana.assertSarifResults()
    assertEquals("DartAnalyze", sarifRulesById().getValue("dart_undefined_identifier").properties?.get("parentRuleId"))
  }

  @Test
  fun `reports diagnostics from root analysis options through SARIF`() {
    qodana.runAnalysis()

    val rootDiagnostic = qodana.manager.sarifRun.results.single { it.ruleId == "dart_undefined_lint" }
    assertEquals(4, qodana.manager.sarifRun.results.size)
    assertEquals(Level.WARNING, rootDiagnostic.level)
    assertEquals(
      "[undefined_lint] 'missing_lint_rule' isn't a recognized lint rule. Try using the name of a recognized lint rule.",
      rootDiagnostic.message.text,
    )
    assertEquals(
      listOf("analysis_options.yaml", "lib/main.dart", "lib/main.dart", "lib/main.dart"),
      dart.sarifResultPaths(),
    )
    val region = rootDiagnostic.singleLocation().physicalLocation.region
    assertEquals(4, region.startLine)
    assertEquals(5, region.startColumn)
  }

  @Test
  fun `Dart diagnostics preserve the severity of each diagnostic type`() {
    qodana.runAnalysis()

    assertEquals(Level.ERROR, qodana.manager.sarifRun.results.single { it.ruleId == "dart_undefined_identifier" }.level)
    assertEquals(Level.WARNING, qodana.manager.sarifRun.results.single { it.ruleId == "dart_unused_local_variable" }.level)
    assertEquals(Level.NOTE, qodana.manager.sarifRun.results.single { it.ruleId == "dart_await_only_futures" }.level)
  }

  @Test
  fun `reports diagnostics only from the selected directory`() {
    qodana.updateQodanaConfig { it.copy(onlyDirectory = Path.of("packages/core")) }
    qodana.runAnalysis()

    assertEquals(
      listOf("packages/core/lib/main.dart", "packages/core/nested_flutter_app/lib/main.dart"),
      dart.sarifResultPaths(),
    )
  }

  @Test
  fun `does not report diagnostics from an excluded Dart file`() {
    qodana.runAnalysis()

    assertEquals(
      listOf("apps/app/lib/main.dart", "packages/core/nested_flutter_app/lib/main.dart", "packages/flutter_app/lib/main.dart"),
      dart.sarifResultPaths(),
    )
  }

  @Test
  fun `does not report diagnostics from an excluded Dart directory`() {
    qodana.runAnalysis()

    assertEquals(listOf("apps/app/lib/main.dart", "packages/flutter_app/lib/main.dart"), dart.sarifResultPaths())
  }

  @Test
  fun `reports diagnostics only from explicitly included files`() {
    qodana.updateQodanaConfig {
      it.copy(
        exclude = listOf(InspectScope("DartAnalyze")),
        include = listOf(
          InspectScope("DartAnalyze", paths = listOf("apps/app/lib/main.dart")),
          InspectScope("DartAnalyze", paths = listOf("packages/core/lib/main.dart")),
        ),
      )
    }

    qodana.runAnalysis()

    assertEquals(listOf("apps/app/lib/main.dart", "packages/core/lib/main.dart"), dart.sarifResultPaths())
  }

  @Test
  fun `reports only changes limited by incremental scope`() {
    val wanted = qodana.qodanaConfig.projectPath.resolve("lib/wanted.dart")
    wanted.writeText("void main() { missing; }\n")
    requireNotNull(LocalFileSystem.getInstance().refreshAndFindFileByNioFile(wanted)).refresh(false, false)

    qodana.updateQodanaConfig {
      it.copy(script = QodanaScriptConfig(SCOPED_SCRIPT_NAME, mapOf("scope-file" to qodana.getTestDataPath("scope.json").toString())))
    }
    PlatformTestUtil.withSystemProperty<RuntimeException>(COVERAGE_SKIP_COMPUTATION_PROPERTY, "true") {
      qodana.runAnalysis()
    }

    assertEquals(1, qodana.manager.sarifRun.results.size)
    qodana.assertSarifResults()
  }

  @Test
  fun `analyzes the project directory regardless of the scope`() {
    qodana.updateQodanaConfig { it.copy(onlyDirectory = Path.of("lib")) }

    qodana.runAnalysis()

    dart.assertRecordedAnalysisDirectories("")
  }

  private fun sarifRulesById() =
    (qodana.manager.sarifRun.tool.driver.rules + qodana.manager.sarifRun.tool.extensions.flatMap { it.rules }).associateBy { it.id }
}
