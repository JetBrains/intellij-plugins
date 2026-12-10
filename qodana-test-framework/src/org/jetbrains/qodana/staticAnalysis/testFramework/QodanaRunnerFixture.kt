package org.jetbrains.qodana.staticAnalysis.testFramework

import com.intellij.application.options.CodeStyle
import com.intellij.codeInspection.GlobalInspectionTool
import com.intellij.codeInspection.InspectionEP
import com.intellij.codeInspection.InspectionProfileEntry
import com.intellij.codeInspection.LocalInspectionEP
import com.intellij.codeInspection.ex.InspectionProfileImpl
import com.intellij.ide.highlighter.ModuleFileType
import com.intellij.ide.highlighter.ProjectFileType
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.PluginPathManager
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.extensions.DefaultPluginDescriptor
import com.intellij.openapi.extensions.ExtensionPoint
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.module.JavaModuleType
import com.intellij.openapi.module.Module
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.module.ModuleType
import com.intellij.openapi.project.Project
import com.intellij.openapi.projectRoots.ProjectJdkTable
import com.intellij.openapi.roots.ModuleRootModificationUtil
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.pom.java.LanguageLevel
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.HeavyTestHelper
import com.intellij.testFramework.IdeaTestUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestApplicationManager
import com.intellij.testFramework.common.runAllSuspend
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.projectFixture
import com.intellij.testFramework.junit5.fixture.tempPathFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import com.jetbrains.qodana.sarif.model.Result
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.annotations.TestOnly
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaConfig
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.LoadedProfile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText

/**
 * Creates the project of the Qodana runner tests: an opened project with the language level 1.6.
 * As in `JavaPsiTestCase`, it is a file-based project, so the project inspection profiles are in `.inspectionProfiles` of the project directory.
 * The project has no module. [qodanaRunnerFixture] adds the module for each test.
 *
 * Declare it in a companion object, so that the tests of a class share one project:
 *
 * ```kotlin
 * companion object {
 *   private val projectFixture = qodanaRunnerProjectFixture()
 * }
 *
 * private val qodana by qodanaRunnerFixture(projectFixture)
 * ```
 */
@TestOnly
fun qodanaRunnerProjectFixture(): TestFixture<Project> = testFixture("qodanaRunnerProjectFixture") {
  val project = projectFixture(iprPathFixture(), openAfterCreation = true).init()
  IdeaTestUtil.setProjectLanguageLevel(project, LanguageLevel.JDK_1_6)
  initialized(project) {}
}

private fun iprPathFixture(): TestFixture<Path> = testFixture("qodanaIprPathFixture") { context ->
  val dir = tempPathFixture().init()
  initialized(dir.resolve(FileUtil.sanitizeFileName(context.testName, false) + ProjectFileType.DOT_DEFAULT_EXTENSION)) {}
}

/**
 * Creates a [QodanaRunnerFixture] on the project of [projectFixture]. [projectFixture] must come from [qodanaRunnerProjectFixture].
 * Declare the result as an instance property, so that each test gets its own fixture.
 *
 * Before the test, the fixture adds a Java module with the mock JDK 1.7, as `JavaPsiTestCase` does.
 * The module has the name of the test method, as the project and the module of `JavaPsiTestCase` have.
 * The SARIF results hold this name. The module file is in the project directory.
 * The fixture copies the directory of [sourcesPath] to [moduleDirectory] in the project directory, and makes it the content root and the source root of the module.
 * When the directory of [sourcesPath] does not exist, the module has no content root.
 * Then the fixture sets up [QodanaTestManager] with the test data of the test.
 *
 * After the test, the fixture cleans up the project as for the next light test, for example it drops the undo history.
 * Then it disposes the module, deletes the files that the test added to the project directory,
 * and disposes [QodanaRunnerFixture.testRootDisposable].
 * The project services keep their state. For example, `InspectionProblemsFoundAggregatorService` keeps the counts of the earlier tests.
 * A class that checks such a state declares [qodanaRunnerProjectFixture] as an instance property, so that each test gets a new project.
 *
 * [testData] is the directory of the test data. [testDataBasePath] gives the directory of the test, relative to [testData],
 * from the test class and the test name. The test name is the test method name without the `test` prefix, with a lowercase first letter.
 * [sourcesPath] gives the directory that the fixture copies to [moduleDirectory].
 * [moduleDirectory] is the path of the module directory, relative to the project directory.
 * An empty path makes the project directory the module directory.
 */
@TestOnly
fun qodanaRunnerFixture(
  projectFixture: TestFixture<Project>,
  testData: Path = QodanaRunnerFixture.DEFAULT_TEST_DATA,
  testDataBasePath: (testClass: Class<*>, testName: String) -> Path = { testClass, testName -> Path.of(testClass.simpleName, testName) },
  sourcesPath: (QodanaRunnerFixture) -> Path = { it.getTestDataPath("sources") },
  moduleDirectory: String = QodanaRunnerFixture.TEST_MODULE,
): TestFixture<QodanaRunnerFixture> = testFixture("qodanaRunnerFixture") { context ->
  val project = projectFixture.init()
  val outputRoot = tempPathFixture().init()
  val testClass = context.extensionContext.requiredTestClass
  val testMethodName = context.extensionContext.requiredTestMethod.name
  val testName = PlatformTestUtil.getTestName(testMethodName, true)
  val projectPath = Paths.get(project.basePath!!)
  val initialChildren = withContext(Dispatchers.IO) { Files.list(projectPath).use { it.map { path -> path.fileName.toString() }.toList() }.toSet() }
  val oldInitInspections = InspectionProfileImpl.INIT_INSPECTIONS
  val fixture = QodanaRunnerFixture(
    project = project,
    testClass = testClass,
    testName = testName,
    outputBasePath = outputRoot.resolve("out"),
    testData = testData,
    testDataBasePath = testDataBasePath(testClass, testName),
    moduleName = FileUtil.sanitizeFileName(testMethodName, false),
  )
  try {
    fixture.setUp(sourcesPath, moduleDirectory)
  }
  catch (e: Throwable) {
    runCatching { fixture.tearDown(initialChildren, oldInitInspections) }.exceptionOrNull()?.let { e.addSuppressed(it) }
    throw e
  }
  initialized(fixture) {
    fixture.tearDown(initialChildren, oldInitInspections)
  }
}

/**
 * Runs Qodana on a test project and checks the SARIF results. Create it with [qodanaRunnerFixture].
 *
 * The test project has one module. By default, the content root of the module has the relative path `test-module`.
 * When a test configures the `include` or `exclude` sections with [updateQodanaConfig],
 * the paths typically start with this prefix.
 *
 * The fixture takes the test data from the directory [getTestDataPath] of the test.
 * This directory contains the following files and directories:
 *
 * | File/directory                  | Purpose                                             |
 * | ------------------------------- | --------------------------------------------------- |
 * | `sources`                       | the contents of the module in `test-module`         |
 * | `inspection-profile.xml`        | the inspection profile, with arbitrary `myName`     |
 * | `baseline-results.sarif.json`   | the (optional) result of the baseline run           |
 * | `expected.sarif.json`           | the expected SARIF output, for [assertSarifResults] |
 * | `qodana.sanity.xml`             | the (optional) sanity inspection profile            |
 * | `qodana.recommended.full.xml`   | the (optional) recommended inspection profile       |
 * | `qodana.starter.full.xml`       | the (optional) starter inspection profile           |
 *
 * Call the members from the test thread, not from the EDT.
 */
@TestOnly
class QodanaRunnerFixture internal constructor(
  val project: Project,
  private val testClass: Class<*>,
  /**
   * The test method name without the `test` prefix, with a lowercase first letter.
   */
  val testName: String,
  /**
   * The output directory of the analysis. It does not exist before the analysis.
   */
  val outputBasePath: Path,
  /**
   * The directory of the test data. The test data names of a test resolve against [testDataBasePath] in it.
   */
  val testData: Path,
  /**
   * The directory of the test data of this test, relative to [testData].
   */
  val testDataBasePath: Path,
  private val moduleName: String,
) {
  companion object {
    /**
     * The test data directory of the Qodana core tests.
     */
    @JvmField
    val DEFAULT_TEST_DATA: Path = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "core", "test-data")

    /**
     * The name of the directory of the module in the project directory.
     */
    const val TEST_MODULE: String = "test-module"

    /**
     * Asserts that the texts are equal after a trim, and ignores the line separator style.
     * It is `UsefulTestCase.assertSameLines` without JUnit 4.
     */
    @JvmStatic
    fun assertSameLines(expected: String, actual: String) {
      assertEquals(StringUtil.convertLineSeparators(expected.trim()), StringUtil.convertLineSeparators(actual.trim()))
    }
  }

  val manager: QodanaTestManager = QodanaTestManager()

  /**
   * The disposable of the test. The fixture disposes it after the test.
   */
  val testRootDisposable: Disposable = Disposer.newDisposable("QodanaRunnerFixture")

  /**
   * The module of the test.
   */
  lateinit var module: Module
    private set

  private val addedModules = mutableListOf<Module>()

  lateinit var qodanaConfig: QodanaConfig
    private set

  private val projectPath: Path get() = Paths.get(project.basePath!!)

  internal suspend fun setUp(sourcesPath: (QodanaRunnerFixture) -> Path, moduleDirectory: String) {
    val moduleFile = projectPath.resolve(moduleName + ModuleFileType.DOT_DEFAULT_EXTENSION)
    module = edtWriteAction {
      ModuleManager.getInstance(project).newModule(moduleFile, JavaModuleType.getModuleType().id)
    }
    val jdk = IdeaTestUtil.getMockJdk17()
    edtWriteAction {
      ProjectJdkTable.getInstance().addJdk(jdk, testRootDisposable)
    }
    ModuleRootModificationUtil.setModuleSdk(module, jdk)
    withContext(Dispatchers.EDT) {
      CodeStyle.setTemporarySettings(project, CodeStyle.createTestSettings())
    }
    IndexingTestUtil.suspendUntilIndexesAreReady(project)

    createTestStructure(sourcesPath(this), moduleDirectory)
    val managerTestData = QodanaTestManager.TestData(project, testRootDisposable, projectPath, outputBasePath, ::getTestDataPath)
    qodanaConfig = manager.setUp(managerTestData)
  }

  private suspend fun createTestStructure(sourceRoot: Path, moduleDirectory: String) {
    val dir = projectPath.resolve(moduleDirectory)
    withContext(Dispatchers.IO) {
      Files.createDirectories(dir)
    }
    if (sourceRoot.exists()) {
      HeavyTestHelper.createTestProjectStructure(module, sourceRoot.toString(), dir, true)
    }
    withContext(Dispatchers.EDT) {
      PsiDocumentManager.getInstance(project).commitAllDocuments()
    }
  }

  internal suspend fun tearDown(initialChildren: Set<String>, oldInitInspections: Boolean) {
    runAllSuspend(
      // drops the temporary code style settings and the undo history, and closes the editors, as for a light project
      { TestApplicationManager.cleanUpProjectForNextTest(project) },
      {
        val modules = addedModules + listOfNotNull(if (this::module.isInitialized) module else null)
        edtWriteAction {
          for (module in modules) {
            if (!module.isDisposed) {
              ModuleManager.getInstance(project).disposeModule(module)
            }
          }
        }
      },
      { deleteAddedFiles(initialChildren) },
      { Disposer.dispose(testRootDisposable) },
      { InspectionProfileImpl.INIT_INSPECTIONS = oldInitInspections },
    )
  }

  private suspend fun deleteAddedFiles(initialChildren: Set<String>) {
    val projectDir = withContext(Dispatchers.IO) {
      LocalFileSystem.getInstance().refreshAndFindFileByNioFile(projectPath)?.also { it.refresh(false, true) }
    } ?: return
    edtWriteAction {
      for (child in projectDir.children) {
        if (child.name !in initialChildren) {
          child.delete(this)
        }
      }
    }
  }

  /**
   * Adds an empty module with the module file `<name>.iml` in the project directory, as `HeavyPlatformTestCase.doCreateRealModule` does.
   * The fixture disposes the module after the test.
   */
  fun createModule(name: String): Module {
    val moduleFile = projectPath.resolve(name + ModuleFileType.DOT_DEFAULT_EXTENSION)
    val newModule = WriteAction.computeAndWait<Module, RuntimeException> {
      ModuleManager.getInstance(project).newModule(moduleFile, ModuleType.EMPTY.id)
    }
    addedModules.add(newModule)
    IndexingTestUtil.waitUntilIndexesAreReady(project)
    return newModule
  }

  fun runAnalysis() {
    manager.runAnalysis(project)
  }

  fun runBeforeAnalysis(action: suspend (QodanaConfig, Project) -> Unit) {
    manager.addBeforeAnalysisAction(action)
  }

  @Suppress("RAW_RUN_BLOCKING")
  fun loadInspectionProfile(): LoadedProfile = runBlocking {
    manager.loadInspectionProfile(project)
  }

  /** Resolves a path in the subdirectory of [testData] that corresponds to this test. */
  fun getTestDataPath(relativePath: String): Path = testData.resolve(testDataBasePath).resolve(relativePath)

  fun updateQodanaConfig(configure: (config: QodanaConfig) -> QodanaConfig) {
    val (config, _) = manager.updateQodanaConfig(projectPath, outputBasePath, configure)
    qodanaConfig = config
  }

  /** Runs an external command in the base path of the project, and checks that it exits successfully. */
  fun run(vararg args: String) {
    val process = ProcessBuilder(*args)
      .directory(File(project.basePath!!))
      .redirectOutput(ProcessBuilder.Redirect.INHERIT)
      .redirectError(ProcessBuilder.Redirect.INHERIT)
      .start()
    process.outputStream.close()
    val exitStatus = process.waitFor()
    if (exitStatus != 0) throw IOException("""Command "${args.joinToString(" ") { "'$it'" }}" exited with status $exitStatus""")
  }

  /**
   * When [QodanaConfig.outputFormat] is set to [org.jetbrains.qodana.staticAnalysis.inspections.runner.OutputFormat.INSPECT_SH_FORMAT],
   * each inspection creates a separate file for its results, in an IDEA-specific format.
   * The SARIF report is then generated from these files.
   */
  fun assertInspectionFilesInOutPath(vararg expected: String) {
    val actual = Files.list(outputBasePath).use { entries ->
      entries
        .filter { it.isRegularFile() }
        .map { it.fileName.toString() }
        .filter { it != ".descriptions.json" && !it.endsWith(".sarif.json") }
        .toList()
    }

    assertEquals(expected.toSortedSet(), actual.toSortedSet())
  }

  fun assertSarifExitCode(expected: Int) {
    assertEquals(expected, manager.sarifRun.invocations[0].exitCode)
  }

  fun assertSarifEnabledRules(vararg expectedRulesIds: String) {
    val allRules = manager.sarifRun.tool.extensions.flatMap { it.rules }
    val enabledRules = allRules.filter { it.defaultConfiguration.enabled }
    assertEquals(expectedRulesIds.toSortedSet(), enabledRules.map { it.id }.toSortedSet())
  }

  fun assertEmptySarifResults() {
    assertEquals(emptyList<Result>(), manager.sarifRun.results)
  }

  fun assertNoSarifResults() {
    assertNull(manager.sarifRun.results)
  }

  /**
   * Asserts that the SARIF output matches `expected.sarif.json` from the test data directory.
   * Before the comparison, the SARIF results are sorted by their location.
   * Qodana writes them in the order of appearance, so that it does not keep all results in memory.
   * Some projects give 100_000 results.
   */
  fun assertSarifResults() {
    val (actualJson, expectedSarif) = manager.computeSarifResult(::getTestDataPath)
    PlatformTestUtil.assertSameLinesWithFile(expectedSarif, actualJson)
  }

  /**
   * Asserts that the SARIF output contains exactly the given problem markers,
   * each in the form "test-module/A.java:5:9: Human-readable message".
   */
  fun assertSarifSummary(vararg expectedEntries: String) {
    val comparator = compareBy<Result> { 0 }
      .thenBy { it.locations[0].physicalLocation.artifactLocation.uri }
      .thenBy { it.locations[0].physicalLocation.region.startLine }
      .thenBy { it.locations[0].physicalLocation.region.charOffset }

    val results = manager.sarifRun.results.sortedWith(comparator)
    val actualEntries = results.map { result ->
      val loc = result.locations[0].physicalLocation
      val locStr = "${loc.artifactLocation.uri}:${loc.region.startLine}:${loc.region.startColumn}"
      "$locStr: ${result.message.text}"
    }

    assertEquals(expectedEntries.joinToString("\n"), actualEntries.joinToString("\n"))
  }

  /**
   * Asserts that the SARIF output contains exactly the given locations, across every result,
   * each in the form "test-module/A.java:5". Use it when a result holds more than one location.
   * The comparison ignores the order, because a result lists its locations in the order of the tool.
   */
  fun assertSarifResultLocations(vararg expectedEntries: String) {
    val actualEntries = manager.sarifRun.results.orEmpty()
      .flatMap { it.locations.orEmpty() }
      .map { "${it.physicalLocation.artifactLocation.uri}:${it.physicalLocation.region.startLine}" }
      .sorted()

    assertEquals(expectedEntries.sorted().joinToString("\n"), actualEntries.joinToString("\n"))
  }

  /** Registers [tool] as a local inspection until the end of the test. */
  fun registerTool(tool: InspectionProfileEntry) {
    val inspection = LocalInspectionEP().apply {
      pluginDescriptor = DefaultPluginDescriptor(PluginId.getId("qodanaTest"), testClass.classLoader)
    }
    register(tool, inspection, LocalInspectionEP.LOCAL_INSPECTION.point)
  }

  /** Registers [tool] as a global inspection until the end of the test. */
  fun registerGlobalTool(tool: GlobalInspectionTool, presentation: String? = null) {
    val inspection = InspectionEP(
      tool.javaClass.canonicalName,
      DefaultPluginDescriptor(PluginId.getId("qodanaTest"), testClass.classLoader)
    )

    register(tool, inspection, InspectionEP.GLOBAL_INSPECTION.point, presentation)
  }

  private fun <T : InspectionEP> register(
    tool: InspectionProfileEntry,
    emptyInspection: T,
    extensionPoint: ExtensionPoint<T>,
    presentation: String? = null,
  ) {
    emptyInspection.apply {
      shortName = tool.shortName
      displayName = tool.displayName
      groupDisplayName = tool.groupDisplayName
      this.presentation = presentation
      level = "WARNING"
      enabledByDefault = true
      implementationClass = tool.javaClass.canonicalName
      groupPath = tool.groupPath.joinToString(",")
    }

    extensionPoint.registerExtension(emptyInspection, testRootDisposable)
  }

  fun assertOpenInIdeJson() {
    val expected = getTestDataPath("expected.open-in-ide.json")
    val actual = qodanaConfig.outPath.resolve("open-in-ide.json")
    PlatformTestUtil.assertSameLinesWithFile(expected.toString(), actual.readText())
  }
}
