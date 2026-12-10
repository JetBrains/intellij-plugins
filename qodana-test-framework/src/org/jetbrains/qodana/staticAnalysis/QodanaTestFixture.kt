package org.jetbrains.qodana.staticAnalysis

import com.intellij.codeInspection.ex.InspectionProfileImpl
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.readAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.roots.ModuleRootManager
import com.intellij.openapi.util.JDOMUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.disposableFixture
import com.intellij.testFramework.junit5.fixture.moduleFixture
import com.intellij.testFramework.junit5.fixture.projectFixture
import com.intellij.testFramework.junit5.fixture.tempPathFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.runBlocking
import org.intellij.lang.annotations.Language
import org.jetbrains.annotations.TestOnly
import org.jetbrains.qodana.license.QodanaLicenseType
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaYamlConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaYamlReader
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.LoadedProfile
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.PreconfiguredRunContextFactory
import org.jetbrains.qodana.staticAnalysis.profile.MainInspectionGroup
import org.jetbrains.qodana.staticAnalysis.profile.QodanaInspectionProfile
import org.jetbrains.qodana.staticAnalysis.profile.QodanaInspectionProfileManager
import org.jetbrains.qodana.staticAnalysis.profile.QodanaProfile
import org.jetbrains.qodana.util.QodanaMessageReporter
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.Path

/**
 * Creates the project of the Qodana tests: an opened project with one module.
 *
 * The module directory is the content root and the source root of the module. It is not the project directory.
 * Declare it in a companion object, so that the tests of a class share one project, and use it with [qodanaFixture]:
 *
 * ```kotlin
 * companion object {
 *   private val projectFixture = qodanaProjectFixture()
 * }
 *
 * private val qodana by qodanaFixture(projectFixture)
 * ```
 */
@TestOnly
fun qodanaProjectFixture(): TestFixture<Project> = testFixture("qodanaProjectFixture") {
  val projectFixture = projectFixture(openAfterCreation = true)
  projectFixture.moduleFixture(tempPathFixture(), addPathToSourceRoot = true).init()
  initialized(projectFixture.init()) {}
}

/**
 * Creates a [QodanaTestFixture] on the project of [projectFixture]. [projectFixture] must come from [qodanaProjectFixture].
 *
 * The fixture sets [InspectionProfileImpl.INIT_INSPECTIONS] for the test.
 * After the test, it deletes the files of the test in [QodanaTestFixture.sourceRoot] and disposes [QodanaTestFixture.testRootDisposable].
 * Declare the result as an instance property, so that each test gets its own fixture.
 */
@TestOnly
fun qodanaFixture(projectFixture: TestFixture<Project>): TestFixture<QodanaTestFixture> = testFixture("qodanaFixture") { context ->
  val project = projectFixture.init()
  initInspectionsFixture().init()
  val disposable = disposableFixture().init()
  val sourceRoot = readAction {
    ModuleRootManager.getInstance(ModuleManager.getInstance(project).modules.single()).sourceRoots.single()
  }
  val fixture = QodanaTestFixture(project, disposable, sourceRoot, context.testName)
  initialized(fixture) {
    fixture.deleteSourceRootChildren()
  }
}

private fun initInspectionsFixture(): TestFixture<Unit> = testFixture("qodanaInitInspectionsFixture") {
  InspectionProfileImpl.INIT_INSPECTIONS = true
  initialized(Unit) {
    InspectionProfileImpl.INIT_INSPECTIONS = false
  }
}

/**
 * The project and the profile helpers of a Qodana test. Create it with [qodanaFixture].
 */
@TestOnly
class QodanaTestFixture internal constructor(
  val project: Project,
  /**
   * The disposable of the test. The fixture disposes it after the test.
   */
  val testRootDisposable: Disposable,
  /**
   * The source root of the module. After the test, the fixture deletes its children.
   */
  val sourceRoot: VirtualFile,
  /**
   * The test name without the `test` prefix.
   */
  val testName: String,
) {
  companion object {
    /**
     * Runs [block] in [runBlocking] and then cancels the child coroutines that [block] left, so that the call returns.
     */
    @JvmStatic
    fun runTest(block: suspend CoroutineScope.() -> Unit) {
      runBlocking {
        block(this)
        this.coroutineContext.cancelChildren()
      }
    }
  }

  val psiManager: PsiManager get() = PsiManager.getInstance(project)

  fun constructProfile(
    config: QodanaConfig,
    loadedProfile: LoadedProfile? = null, // workaround because load call suspends
  ): QodanaProfile = runBlocking {
    val loaded = loadedProfile ?: LoadedProfile.load(config, project, QodanaMessageReporter.DEFAULT)
    val factory = PreconfiguredRunContextFactory(
      config,
      QodanaMessageReporter.DEFAULT,
      project,
      loaded,
    )
    val context = factory.openRunContext(this)
    this.coroutineContext.cancelChildren() // to cancel child coroutines which blocks execution
    context.qodanaProfile
  }

  fun writeProfile(profile: InspectionProfileImpl): String {
    return JDOMUtil.writeElement(profile.writeScheme())
  }

  fun qodanaConfig(@Language("YAML") config: String = ""): QodanaConfig {
    val yaml = QodanaYamlReader.parse(config)
      .getOrThrow()
    return qodanaConfig(yaml)
  }

  fun qodanaConfig(yaml: QodanaYamlConfig): QodanaConfig {
    return QodanaConfig.fromYaml(projectPath(), Paths.get("unused"), yaml = yaml)
  }

  inline fun qodanaConfig(cfg: QodanaConfig.() -> QodanaConfig): QodanaConfig =
    qodanaConfig(QodanaYamlConfig.EMPTY_V1).cfg()

  fun projectPath(): Path = Path(project.guessProjectDir()?.path ?: project.basePath ?: "")

  fun parseXmlProfile(@Language("XML") xml: String): QodanaInspectionProfile {
    val element = JDOMUtil.load(xml)
    val inspectionProfile = QodanaInspectionProfile.newFromXml(element, name = null, profileManager = QodanaInspectionProfileManager.getInstance(project))
    inspectionProfile.lockProfile(true)

    val qodanaProfile = QodanaProfile(MainInspectionGroup(inspectionProfile), emptyList(), project, QodanaLicenseType.ULTIMATE_PLUS)
    return qodanaProfile.effectiveProfile.apply { name = "foo" }
  }

  internal fun deleteSourceRootChildren() {
    WriteCommandAction.runWriteCommandAction(project) {
      if (sourceRoot.isValid) {
        for (child in sourceRoot.children) {
          child.delete(this)
        }
      }
    }
  }
}
