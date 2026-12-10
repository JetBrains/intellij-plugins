package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.vcs.Ignored
import com.intellij.openapi.vcs.ProjectLevelVcsManager
import com.intellij.openapi.vcs.VcsIgnoreChecker
import com.intellij.openapi.vcs.changes.VcsIgnoreManagerImpl
import com.intellij.openapi.vcs.impl.ProjectLevelVcsManagerImpl
import com.intellij.openapi.vfs.newvfs.RefreshQueue
import com.intellij.project.stateStore
import com.intellij.testFramework.HeavyTestHelper
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import git4idea.GitVcs
import git4idea.repo.GitRepositoryFiles
import git4idea.test.createRepository
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import java.io.File
import java.nio.file.Path

/**
 * Creates a [QodanaRunnerWithVcsFixture] on the project of [projectFixture], which comes from `qodanaRunnerProjectFixture()`.
 * The fixture creates a Git repository in the project directory, with an initial commit when [makeInitialCommit] is true.
 * [testDataBasePath] is the parameter of [qodanaRunnerFixture].
 *
 * Declare [projectFixture] as an instance property, so that each test gets a new project.
 * The repository adds a VCS mapping to the project, and the leak check after each test reports its file pointer.
 * The ignored-file state of the repository also stays in the project.
 */
internal fun qodanaRunnerWithVcsFixture(
  projectFixture: TestFixture<Project>,
  testDataBasePath: (testClass: Class<*>, testName: String) -> Path = { testClass, testName -> Path.of(testClass.simpleName, testName) },
  makeInitialCommit: Boolean = true,
): TestFixture<QodanaRunnerWithVcsFixture> = testFixture("qodanaRunnerWithVcsFixture") {
  val qodana = qodanaRunnerFixture(projectFixture, testDataBasePath = testDataBasePath).init()
  val fixture = QodanaRunnerWithVcsFixture(qodana)
  fixture.setUp(makeInitialCommit)
  initialized(fixture) {}
}

/**
 * Runs Qodana on a test project in a Git repository. Create it with [qodanaRunnerWithVcsFixture].
 */
internal class QodanaRunnerWithVcsFixture(val qodana: QodanaRunnerFixture) {
  private lateinit var gitIgnoreChecker: VcsIgnoreChecker

  private val project: Project get() = qodana.project

  private val projectPath: String
    get() = FileUtil.toSystemIndependentName(project.stateStore.projectBasePath.toString())

  internal fun setUp(makeInitialCommit: Boolean) {
    createRepository(project, projectPath, makeInitialCommit)

    (project.service<ProjectLevelVcsManager>() as ProjectLevelVcsManagerImpl).waitForInitialized()

    gitIgnoreChecker = VcsIgnoreManagerImpl.EP_NAME.extensionList.find { it.supportedVcs == GitVcs.getKey() }
                       ?: throw IllegalStateException("Cannot find registered GitRootChecker")
  }

  fun createGitIgnoreFile(text: String) {
    val file = File("$projectPath/${GitRepositoryFiles.GITIGNORE}")
    file.writeText(text)
    RefreshQueue.getInstance().refreshPaths(false, false, null, listOf(file.toPath()))
  }

  fun fileIsIgnored(file: Path): Boolean =
    gitIgnoreChecker.isIgnored(HeavyTestHelper.getOrCreateProjectBaseDir(project), file) is Ignored
}
