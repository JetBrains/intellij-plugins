package org.jetbrains.qodana.dart

import com.intellij.codeInspection.GlobalInspectionTool
import com.intellij.codeInspection.InspectionEP
import com.intellij.codeInspection.InspectionProfileEntry
import com.intellij.openapi.application.PluginPathManager
import com.intellij.openapi.extensions.DefaultPluginDescriptor
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.project.Project
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import com.jetbrains.qodana.sarif.model.Location
import com.jetbrains.qodana.sarif.model.Result
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.inspections.runner.globalOutput.GlobalOutputConsumer
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.junit.jupiter.api.Assertions.assertEquals
import java.nio.file.Path

private val DART_TEST_DATA: Path = Path.of(PluginPathManager.getPluginHomePath("qodana"), "dart", "test-data")

/**
 * Creates a [DartAnalyzeQodanaFixture] on the project of [projectFixture], which comes from `qodanaRunnerProjectFixture()`.
 *
 * The fixture copies the directory of [projectSourcePath] to the project directory, and makes the project directory the content root of the module.
 * Then it selects the `DartAnalyze` profile, and registers the Dart inspections with the runner factory of [createRunnerFactory].
 * The default runner factory replays the responses of [analyzeResponses]. The fixture calls [analyzeResponses] once before the test.
 * The runner keeps the returned map, so a test can change a mutable map.
 *
 * [testDataBasePath] gives the test data directory of the test, relative to `dart/test-data`, from the test class and the test name.
 */
internal fun dartAnalyzeQodanaFixture(
  projectFixture: TestFixture<Project>,
  testDataBasePath: (testClass: Class<*>, testName: String) -> Path = { testClass, _ -> Path.of(testClass.simpleName) },
  projectSourcePath: (QodanaRunnerFixture) -> Path = { it.getTestDataPath("sources/test-module") },
  analyzeResponses: (QodanaRunnerFixture) -> Map<String, RecordedDartAnalyzeResponse> = { emptyMap() },
  createRunnerFactory: ((QodanaRunnerFixture, MutableList<Pair<String, String>>) -> DartAnalyzeRunnerFactory)? = null,
): TestFixture<DartAnalyzeQodanaFixture> = testFixture("dartAnalyzeQodanaFixture") {
  val qodana = qodanaRunnerFixture(
    projectFixture,
    testData = DART_TEST_DATA,
    testDataBasePath = testDataBasePath,
    sourcesPath = projectSourcePath,
    moduleDirectory = "",
  ).init()
  val fixture = DartAnalyzeQodanaFixture(qodana)
  val runnerFactory = createRunnerFactory?.invoke(qodana, fixture.analyzerExecutions)
                      ?: DartAnalyzeTestRunnerFactory(Path.of(qodana.project.basePath!!), analyzeResponses(qodana), fixture.analyzerExecutions).create()
  fixture.setUp(runnerFactory)
  initialized(fixture) {}
}

/**
 * Runs Qodana with the Dart inspections on a test project. Create it with [dartAnalyzeQodanaFixture].
 */
internal class DartAnalyzeQodanaFixture(val qodana: QodanaRunnerFixture) {
  internal val analyzerExecutions: MutableList<Pair<String, String>> = mutableListOf()

  internal fun setUp(runnerFactory: DartAnalyzeRunnerFactory) {
    qodana.updateQodanaConfig { it.copy(profile = QodanaProfileConfig.named("qodana.single:DartAnalyze")) }
    registerDartTool("DartAnalyze", DartAnalyzeGlobalInspection::class.java) {
      DartAnalyzeGlobalInspection(runnerFactory)
    }
    registerDartTool(DART_SANITY_INSPECTION_ID, DartAnalyzeSanityInspection::class.java) {
      DartAnalyzeSanityInspection(runnerFactory)
    }
    GlobalOutputConsumer.EP_NAME.point.registerExtension(DartAnalyzeGlobalOutputConsumer(), qodana.testRootDisposable)
  }

  private fun registerDartTool(
    shortName: String,
    toolClass: Class<out GlobalInspectionTool>,
    factory: () -> GlobalInspectionTool,
  ) {
    val inspection = object : InspectionEP() {
      override fun instantiateTool(): InspectionProfileEntry = factory().also {
        it.nameProvider = this
      }
    }
    inspection.implementationClass = toolClass.name
    inspection.shortName = shortName
    inspection.enabledByDefault = true
    inspection.pluginDescriptor = DefaultPluginDescriptor(PluginId.getId("qodanaTest"), javaClass.classLoader)
    InspectionEP.GLOBAL_INSPECTION.point.registerExtension(inspection, qodana.testRootDisposable)
  }

  fun sarifResultPaths(): List<String> =
    qodana.manager.sarifRun.results.map { it.singleLocation().physicalLocation.artifactLocation.uri }.sorted()

  fun assertRecordedAnalysisDirectories(vararg directories: String) {
    assertEquals(
      directories.toList().sorted(),
      analyzerExecutions.filter { it.first == "analyze" }.map { it.second }.sorted(),
      "Unexpected Dart analysis directories",
    )
  }
}

internal fun Result.singleLocation(): Location = locations.let {
  assertEquals(1, it.size, "Expected exactly one location for SARIF result '$ruleId'")
  it[0]
}
