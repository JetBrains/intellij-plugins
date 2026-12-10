package org.jetbrains.qodana.ui.ci

import com.intellij.openapi.application.ApplicationInfo
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.readText
import com.intellij.testFramework.EditorTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.assertj.core.api.Assertions.assertThat
import org.intellij.lang.annotations.Language
import org.jetbrains.qodana.QODANA_TEST_DATA_BASE_PATH
import org.jetbrains.qodana.assertSingleNotificationWithMessage
import org.jetbrains.qodana.coroutines.QodanaDispatchers
import org.jetbrains.qodana.dispatchAllTasksOnUi
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.report.BannerContentProvider
import org.jetbrains.qodana.runDispatchingOnUi
import org.jetbrains.qodana.ui.ProjectVcsDataProviderMock
import org.jetbrains.qodana.ui.ci.providers.CIConfigFileState
import org.jetbrains.qodana.ui.ci.providers.gitlab.SetupGitLabCIViewModel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.io.path.Path

@TestDataPath($$"$PROJECT_ROOT/contrib/qodana/core/test-data/SetupGitLabCIViewModelTest")
@TestApplication
class SetupGitLabCIViewModelTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture, "$QODANA_TEST_DATA_BASE_PATH/SetupGitLabCIViewModelTest")

  private val emptyProjectVcsDataProvider = ProjectVcsDataProviderMock()

  @BeforeEach
  fun setUp() {
    setUpProject()
  }

  private fun setUpProject() {
    invokeAndWaitIfNeeded {
      qodanaFixture.copyProjectTestData(qodanaFixture.getTestName(true).trim())
    }
  }

  @AfterEach
  fun tearDown() {
    qodanaFixture.scope.cancel()
    EditorTestUtil.releaseAllEditors()
  }

  @Test
  fun `test no yaml in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
  }

  @Test
  fun `test yaml in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.Physical::class.java)
    assertThat(configState.ciConfigFileState.document.text.updateVersion()).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml in project without qodana section`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)
    assertThat(configState.ciConfigFileState.document.text).startsWith(expectedText)
  }

  @Test
  fun `test yaml appeared in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
    dispatchAllTasksOnUi()

    createPhysicalConfigYml()

    val newConfigState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filter { it !== configState }.first()
    assertThat(newConfigState).isNotNull
    assertThat(newConfigState!!.ciConfigFileState).isNotNull
    assertThat(newConfigState.ciConfigFileState).isInstanceOf(CIConfigFileState.Physical::class.java)
    assertThat(newConfigState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml disappeared in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.Physical::class.java)
    assertThat(configState.ciConfigFileState.document.text.updateVersion()).isEqualTo(expectedText)

    dispatchAllTasksOnUi()

    deletePhysicalConfigYml()

    val newConfigState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filter { it !== configState }.first()
    assertThat(newConfigState).isNotNull
    assertThat(newConfigState!!.ciConfigFileState).isNotNull
    assertThat(newConfigState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
  }

  @Test
  fun `test write inMemory`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
    assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)

    val nullFile = physicalConfigYml()
    assertThat(nullFile).isNull()

    configState.ciConfigFileState.writeFile()

    val physicalConfigFile = physicalConfigYml()
    assertThat(physicalConfigFile).isNotNull
    assertThat(physicalConfigFile?.readText()).isEqualTo(expectedText)
  }

  @Test
  fun `test update inMemoryPatch config`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    @Language("YAML")
    val initialText = """
      another:
        image: another-image
    """.trimIndent()

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)
    assertThat(configState.ciConfigFileState.document.text).isNotEqualTo(expectedText)

    configState.ciConfigFileState.writeFile()

    val physicalConfigFile = physicalConfigYml()
    assertThat(physicalConfigFile).isNotNull
    assertThat(physicalConfigFile?.readText()).isEqualTo(expectedText + "\n\n" + initialText)
  }

  @Test
  fun `test finishProviderFlow`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
    assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)

    val nullFile = physicalConfigYml()
    assertThat(nullFile).isNull()

    val action = viewModel.finishProviderFlow.first()
    assertThat(action).isNotNull

    qodanaFixture.assertSingleNotificationWithMessage("Qodana will monitor code quality when changes are pushed to the remote") {
      action!!()
    }

    val physicalConfigFile = physicalConfigYml()
    assertThat(physicalConfigFile).isNotNull
    assertThat(physicalConfigFile?.readText()).isEqualTo(expectedText)
  }

  @Test
  fun `test setting git branches`(): Unit = runDispatchingOnUi {
    val projectVcsDataProviderWithBranches = ProjectVcsDataProviderMock(
      projectBranches = listOf("main", "dev", "another"),
      currentBranch = "test-branch"
    )
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, projectVcsDataProviderWithBranches)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)

    assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test sarif baseline in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    assertThat(configState).isNotNull
    assertThat(configState.ciConfigFileState).isNotNull
    assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)

    assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test banner visible`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupGitLabCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)
    dispatchAllTasksOnUi()

    var banner: BannerContentProvider? = null

    qodanaFixture.scope.launch(QodanaDispatchers.Default) {
      viewModel.baseSetupCIViewModel.bannerContentProviderFlow.collect {
        banner = it
      }
    }

    dispatchAllTasksOnUi()
    assertThat(banner).isNotNull
  }

  private val expectedText: String
    get() = qodanaFixture.fixture.tempDirFixture.getFile("expected.yml")?.readText()?.updateVersion() ?: ""

  private fun physicalConfigYml(): VirtualFile? {
    return qodanaFixture.fixture.tempDirFixture.getFile(".gitlab-ci.yml")
  }

  private suspend fun createPhysicalConfigYml() {
    edtWriteAction {
      qodanaFixture.fixture.tempDirFixture.createFile(".gitlab-ci.yml", expectedText)
    }
  }

  private suspend fun deletePhysicalConfigYml() {
    edtWriteAction {
      qodanaFixture.fixture.tempDirFixture.getFile(".gitlab-ci.yml")!!.delete(this)
    }
  }

  private fun String.updateVersion(): String {
    val ideMajorVersion = ApplicationInfo.getInstance().majorVersion
    val ideMinorVersion = ApplicationInfo.getInstance().minorVersionMainPart
    return this
      .replace("<VERSION_PLACEHOLDER>", "v$ideMajorVersion.$ideMinorVersion")
  }
}