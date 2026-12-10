package org.jetbrains.qodana.staticAnalysis.inspections.coverage

import com.intellij.codeInspection.ex.InspectionProfileImpl
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.PluginPathManager
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.projectRoots.ProjectJdkTable
import com.intellij.openapi.projectRoots.Sdk
import com.intellij.openapi.roots.ModuleRootModificationUtil
import com.intellij.openapi.roots.ex.ProjectRootManagerEx
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.io.NioFiles
import com.intellij.rt.coverage.data.LineData
import com.intellij.rt.coverage.data.ProjectData
import com.intellij.rt.coverage.util.ProjectDataLoader
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestApplicationManager
import com.intellij.testFramework.common.runAllSuspend
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.TestFixtureInitializer
import com.intellij.testFramework.junit5.fixture.projectFixture
import com.intellij.testFramework.junit5.fixture.tempPathFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.annotations.TestOnly
import org.jetbrains.qodana.coverage.CHANGED_LINES_FILE_NAME
import org.jetbrains.qodana.coverage.readChangedLinesPayload
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaScriptConfig
import org.jetbrains.qodana.staticAnalysis.inspections.coverageData.COVERAGE_DATA
import org.jetbrains.qodana.staticAnalysis.inspections.coverageData.QodanaCoverageComputationState
import org.jetbrains.qodana.staticAnalysis.script.scoped.SCOPED_SCRIPT_NAME
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaTestManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.fail
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.createDirectories

/**
 * Opens the project of a coverage test from a directory of the Qodana test data, as it is: the directory is not copied.
 * By default, it is `<test data>/<test class>/sources`. [sourcesPath] gives another directory from the test class.
 *
 * When [jdk] is not null, the fixture registers the JDK until the project closes and sets it on each module of the project.
 * Then it calls [setUpProject], for example to set an SDK of another language.
 *
 * Declare it in a companion object, so that the tests of a class share one project.
 * Declare it as an instance property when a test leaves project state that the next test sees.
 */
@TestOnly
fun qodanaCoverageProjectFixture(
  sourcesPath: (testClass: Class<*>) -> Path = { QodanaCoverageInspectionFixture.TEST_DATA.resolve(it.simpleName).resolve("sources") },
  jdk: (() -> Sdk)? = null,
  setUpProject: suspend (Project) -> Unit = {},
): TestFixture<Project> = testFixture("qodanaCoverageProjectFixture") { context ->
  val path = sourcesPath(context.extensionContext.requiredTestClass)
  val project = openCoverageProject(path, jdk, setUpProject)
  initialized(project) {}
}

/**
 * Creates a [QodanaCoverageInspectionFixture] for the inspection [inspection] on the project of [projectFixture].
 * Declare the result as an instance property, so that each test gets its own fixture.
 *
 * [testDataBasePath] gives the directory of the test data of the test, relative to [QodanaCoverageInspectionFixture.TEST_DATA],
 * from the test class and the test name.
 * The test name is the test method name without the `test` prefix, with a lowercase first letter.
 */
@TestOnly
fun qodanaCoverageInspectionFixture(
  projectFixture: TestFixture<Project>,
  inspection: String,
  testDataBasePath: (testClass: Class<*>, testName: String) -> Path = { testClass, testName -> Path.of(testClass.simpleName, testName) },
): TestFixture<QodanaCoverageInspectionFixture> = testFixture("qodanaCoverageInspectionFixture") { context ->
  val project = projectFixture.init()
  val testClass = context.extensionContext.requiredTestClass
  val testName = PlatformTestUtil.getTestName(context.extensionContext.requiredTestMethod.name, true)
  val outputBasePath = tempPathFixture().init().resolve("out")
  val fixture = QodanaCoverageInspectionFixture(project, inspection, testName, testDataBasePath(testClass, testName), outputBasePath)
  initFixture(fixture)
}

/**
 * Creates a [QodanaCoverageInspectionFixture] for an auto-discovery test of the inspection [inspection] in the location case [case].
 * Declare it as an instance property of a class with `@ParameterizedClass`, which gets [case] in its constructor.
 *
 * The test data of a class is in `<test data>/<test class>/`:
 * - `project/`: the minimal project without any report;
 * - `report.<ext>`: the report;
 * - `expected.sarif.json`: the expected SARIF. It is the same for each location, because the same report is loaded.
 *
 * Before each test, the fixture copies `project/` to [projectDirName] in a new temp directory,
 * and copies the reports to [Case.placements] in the copy.
 * Then it calls [prepareProject] with the project directory and [QodanaCoverageInspectionFixture.getTestDataPath], and opens the project.
 * [jdk] and [setUpProject] work as in [qodanaCoverageProjectFixture].
 */
@TestOnly
fun qodanaCoverageDiscoveryFixture(
  inspection: String,
  case: QodanaCoverageInspectionFixture.Case,
  projectDirName: String = "project",
  jdk: (() -> Sdk)? = null,
  prepareProject: (projectRoot: Path, getTestDataPath: (String) -> Path) -> Unit = { _, _ -> },
  setUpProject: suspend (Project) -> Unit = {},
): TestFixture<QodanaCoverageInspectionFixture> = testFixture("qodanaCoverageDiscoveryFixture") { context ->
  val testDataBasePath = Path.of(context.extensionContext.requiredTestClass.simpleName)
  val getTestDataPath = { relativePath: String -> QodanaCoverageInspectionFixture.TEST_DATA.resolve(testDataBasePath).resolve(relativePath) }
  val root = tempPathFixture().init()
  val projectRoot = withContext(Dispatchers.IO) {
    val target = root.resolve(projectDirName)
    target.parent?.createDirectories()
    NioFiles.copyRecursively(getTestDataPath("project"), target)
    val projectRoot = target.toRealPath()
    for ((fixture, location) in case.placements) {
      val report = projectRoot.resolve(location)
      report.parent?.createDirectories()
      Files.copy(getTestDataPath(fixture), report)
    }
    prepareProject(projectRoot, getTestDataPath)
    projectRoot
  }
  val project = openCoverageProject(projectRoot, jdk, setUpProject)
  val outputBasePath = tempPathFixture().init().resolve("out")
  initFixture(QodanaCoverageInspectionFixture(project, inspection, case.name, testDataBasePath, outputBasePath))
}

private suspend fun TestFixtureInitializer.R<QodanaCoverageInspectionFixture>.initFixture(
  fixture: QodanaCoverageInspectionFixture,
): TestFixtureInitializer.InitializedTestFixture<QodanaCoverageInspectionFixture> {
  val oldInitInspections = InspectionProfileImpl.INIT_INSPECTIONS
  try {
    fixture.setUp()
  }
  catch (e: Throwable) {
    runCatching { fixture.tearDown(oldInitInspections) }.exceptionOrNull()?.let { e.addSuppressed(it) }
    throw e
  }
  return initialized(fixture) {
    fixture.tearDown(oldInitInspections)
  }
}

private suspend fun TestFixtureInitializer.R<*>.openCoverageProject(
  path: Path,
  jdk: (() -> Sdk)?,
  setUpProject: suspend (Project) -> Unit,
): Project {
  val project = projectFixture(existingPathFixture(path)).init()
  if (jdk != null) {
    val sdk = jdk()
    edtWriteAction {
      ProjectRootManagerEx.getInstanceEx(project).mergeRootsChangesDuring {
        // as HeavyPlatformTestCase.setUpJdk: the JDK stays in the table until the project closes
        ProjectJdkTable.getInstance().addJdk(sdk, project)
        for (module in ModuleManager.getInstance(project).modules) {
          ModuleRootModificationUtil.setModuleSdk(module, sdk)
        }
      }
    }
  }
  setUpProject(project)
  IndexingTestUtil.suspendUntilIndexesAreReady(project)
  return project
}

private fun existingPathFixture(path: Path): TestFixture<Path> = testFixture("qodanaCoverageExistingPathFixture") {
  initialized(path) {}
}

/**
 * Runs a coverage inspection of Qodana on the project of a coverage test, and checks the results.
 * Create it with [qodanaCoverageInspectionFixture] or [qodanaCoverageDiscoveryFixture].
 *
 * The fixture takes the test data from the directory [getTestDataPath] of the test.
 * [QodanaTestManager] reads `inspection-profile.xml`, `qodana.yaml` and `expected.sarif.json` there.
 * The coverage data of [runUnderCover] is in `coverage/`, and the golden artifacts are in `artifacts/`.
 *
 * Before the test, the fixture sets up [QodanaTestManager]. After the test, it cleans up the project as for the next light test,
 * for example it closes the editors, and disposes [testRootDisposable].
 * The project services keep their state.
 *
 * Call the members from the test thread, not from the EDT.
 */
@TestOnly
class QodanaCoverageInspectionFixture internal constructor(
  val project: Project,
  val inspection: String,
  /**
   * The test method name without the `test` prefix, with a lowercase first letter.
   * In a discovery test, it is the name of the [Case].
   */
  val testName: String,
  /**
   * The directory of the test data of this test, relative to [TEST_DATA].
   */
  val testDataBasePath: Path,
  private val outputBasePath: Path,
) {
  companion object {
    /**
     * The test data directory of the Qodana core tests.
     */
    @JvmField
    val TEST_DATA: Path = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "core", "test-data")
  }

  /**
   * The test data directory of the Qodana core tests, the same as [TEST_DATA].
   */
  val testData: Path get() = TEST_DATA

  private val manager = QodanaTestManager()

  /**
   * The disposable of the test. The fixture disposes it after the test, before the project closes.
   */
  val testRootDisposable: Disposable = Disposer.newDisposable("QodanaCoverageInspectionFixture")

  lateinit var qodanaConfig: QodanaConfig
    private set

  private val projectPath: Path get() = Paths.get(project.basePath!!)

  internal fun setUp() {
    val managerTestData = QodanaTestManager.TestData(project, testRootDisposable, projectPath, outputBasePath, ::getTestDataPath)
    qodanaConfig = manager.setUp(managerTestData)
  }

  internal suspend fun tearDown(oldInitInspections: Boolean) {
    runAllSuspend(
      { TestApplicationManager.cleanUpProjectForNextTest(project) },
      { Disposer.dispose(testRootDisposable) },
      { InspectionProfileImpl.INIT_INSPECTIONS = oldInitInspections },
    )
  }

  /** Resolves a path in the subdirectory of [testData] that corresponds to this test. */
  fun getTestDataPath(relativePath: String): Path = testData.resolve(testDataBasePath).resolve(relativePath)

  private fun getProfileConfig(relativePath: String): QodanaProfileConfig {
    return QodanaProfileConfig.fromPath(getTestDataPath(relativePath).toString())
  }

  /** Asserts that the SARIF output matches `expected.sarif.json` from the test data directory. */
  fun assertSarifResults() {
    val (actualJson, expectedSarif) = manager.computeSarifResult(::getTestDataPath)
    PlatformTestUtil.assertSameLinesWithFile(expectedSarif, actualJson)
  }

  fun assertNoCoverageProblems() {
    assertTrue(manager.sarifRun.results.none { it.ruleId == inspection })
  }

  /** Runs the inspection with the coverage data that the project holds. */
  fun runUnderCoverDataInSources(customProfile: String? = null) {
    val customProfileConfig = customProfile?.let { getProfileConfig(it) }
    val (config, _) = manager.updateQodanaConfig(projectPath, outputBasePath) {
      it.copy(
        include = listOf(InspectScope(inspection)),
        profile = customProfileConfig ?: QodanaProfileConfig.named("empty")
      )
    }
    qodanaConfig = config
    manager.runAnalysis(project)
  }

  /** Runs the inspection with the coverage data of `coverage/` in the test data directory. */
  fun runUnderCover(customProfile: String? = null) {
    try {
      System.setProperty(COVERAGE_DATA, testData.resolve(testDataBasePath).resolve("coverage").toString())
      runUnderCoverDataInSources(customProfile)
    }
    finally {
      System.clearProperty(COVERAGE_DATA)
    }
  }

  /**
   * Runs the inspection of a discovery test: without [COVERAGE_DATA], so that the inspection finds the report in the project.
   * Then asserts the SARIF results. The old value of [COVERAGE_DATA] comes back after the run.
   */
  fun runDiscovery() {
    val preciousCoverageDataValue = System.getProperty(COVERAGE_DATA)
    try {
      System.clearProperty(COVERAGE_DATA)
      runUnderCoverDataInSources()
      assertSarifResults()
    }
    finally {
      preciousCoverageDataValue?.let { System.setProperty(COVERAGE_DATA, it) } ?: System.clearProperty(COVERAGE_DATA)
    }
  }

  /**
   * Run the inspection through the scoped script over [scopeJson]
   */
  fun runIncrementalAnalysis(
    stage: QodanaCoverageComputationState,
    scopeJson: String
  ) {
    require(stage.isIncrementalAnalysis()) { "Stage must be incremental, got $stage" }
    val computationProperty = when (stage) {
      QodanaCoverageComputationState.SKIP_COMPUTE -> "qodana.skip.coverage.computation"
      QodanaCoverageComputationState.SKIP_REPORT -> "qodana.skip.coverage.issues.reporting"
      QodanaCoverageComputationState.INCREMENTAL_REPORT -> "qodana.incremental.coverage.issues.reporting"
      QodanaCoverageComputationState.DEFAULT -> error("The default state is not incremental")
    }
    val scopeFile = Files.createTempFile("qodana-scope", ".json")
    try {
      Files.writeString(scopeFile, scopeJson.trimIndent())
      System.setProperty(COVERAGE_DATA, testData.resolve(testDataBasePath).resolve("coverage").toString())
      System.setProperty(computationProperty, "true")
      val (config, _) = manager.updateQodanaConfig(projectPath, outputBasePath) {
        it.copy(
          script = QodanaScriptConfig(SCOPED_SCRIPT_NAME, mapOf("scope-file" to scopeFile.toString())),
          profile = QodanaProfileConfig.named("qodana.single:$inspection"),
        )
      }
      qodanaConfig = config
      manager.runAnalysis(project)
    }
    finally {
      System.clearProperty(computationProperty)
      System.clearProperty(COVERAGE_DATA)
      Files.deleteIfExists(scopeFile)
    }
  }

  fun assertChangedLines(expected: Map<String, Set<Int>>) {
    val payload = readChangedLinesPayload(qodanaConfig.coverage.coveragePath.resolve(CHANGED_LINES_FILE_NAME))
    if (expected.isEmpty()) {
      assertNull(payload, "Expected no changed-lines artifact to be produced")
      return
    }
    assertNotNull(payload, "Changed-lines artifact was not produced")
    assertEquals(expected, payload!!.files)
  }

  /**
   * Assert that the serialized coverage [ProjectData] produced under [engineName] contains exactly the same
   * information as the golden stored in `artifacts/<goldenFileName>`. When the golden is missing it is created from
   * the produced artifact
   */
  fun assertCoverageProjectDataMatchesGolden(engineName: String, goldenFileName: String) {
    val actualFile = qodanaConfig.coverage.coveragePath.resolve(engineName)
    assertTrue(Files.isRegularFile(actualFile), "Coverage artifact '$engineName' was not produced at $actualFile")

    val goldenFile = getTestDataPath("artifacts/$goldenFileName")
    if (!Files.isRegularFile(goldenFile)) {
      Files.createDirectories(goldenFile.parent)
      Files.copy(actualFile, goldenFile)
      fail("Golden coverage artifact was missing and has been created at $goldenFile. Re-run the test to validate it.")
    }

    val expected = ProjectDataLoader.load(goldenFile.toFile())
    val actual = ProjectDataLoader.load(actualFile.toFile())
    assertEquals(canonicalizeCoverage(expected), canonicalizeCoverage(actual))
  }

  fun assertChangedLinesMatchesGolden(goldenFileName: String = CHANGED_LINES_FILE_NAME) {
    val actualFile = qodanaConfig.coverage.coveragePath.resolve(CHANGED_LINES_FILE_NAME)
    assertTrue(Files.isRegularFile(actualFile), "Changed-lines artifact was not produced at $actualFile")

    val goldenFile = getTestDataPath("artifacts/$goldenFileName")
    if (!Files.isRegularFile(goldenFile)) {
      Files.createDirectories(goldenFile.parent)
      Files.copy(actualFile, goldenFile)
      fail("Golden changed-lines artifact was missing and has been created at $goldenFile. Re-run the test to validate it.")
    }

    val expected = readChangedLinesPayload(goldenFile)
    val actual = readChangedLinesPayload(actualFile)
    assertNotNull(expected, "Golden changed-lines artifact could not be parsed: $goldenFile")
    assertNotNull(actual, "Produced changed-lines artifact could not be parsed: $actualFile")
    assertEquals(expected!!.files, actual!!.files)
  }

  private fun canonicalizeCoverage(data: ProjectData): Map<String, Map<Int, String>> {
    return data.classes.entries
      .sortedBy { it.key }
      .associate { (name, classData) ->
        @Suppress("UNCHECKED_CAST")
        val lines = (classData.lines as Array<LineData?>?)?.filterNotNull().orEmpty()
        name to lines
          .sortedBy { it.lineNumber }
          .associate { it.lineNumber to "hits=${it.hits};status=${it.status}" }
      }
  }

  /** A report location of a discovery test: the report [testDataLocation] of the test data goes to [projectReportLocation] in the project. */
  data class ReportLocation(
    val testDataLocation: String,
    val projectReportLocation: String
  )

  /** A location case of a discovery test. [qodanaCoverageDiscoveryFixture] copies the reports to [placements]. */
  data class Case(val name: String, val placements: List<ReportLocation>) {
    constructor(name: String, vararg placements: ReportLocation) : this(name, placements.toList())

    override fun toString(): String = name
  }
}
