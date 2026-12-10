package org.jetbrains.qodana.ui.ci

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
import org.assertj.core.api.Assertions
import org.jetbrains.qodana.QODANA_TEST_DATA_BASE_PATH
import org.jetbrains.qodana.assertSingleNotificationWithMessage
import org.jetbrains.qodana.coroutines.QodanaDispatchers
import org.jetbrains.qodana.dispatchAllTasksOnUi
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.report.BannerContentProvider
import org.jetbrains.qodana.runDispatchingOnUi
import org.jetbrains.qodana.ui.ProjectVcsDataProviderMock
import org.jetbrains.qodana.ui.ci.providers.CIConfigFileState
import org.jetbrains.qodana.ui.ci.providers.bitbucket.SetupBitbucketCIViewModel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.io.path.Path

@TestDataPath($$"$PROJECT_ROOT/contrib/qodana/core/test-data/SetupBitbucketCIViewModelTest")
@TestApplication
class SetupBitbucketCIViewModelTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture, "$QODANA_TEST_DATA_BASE_PATH/SetupBitbucketCIViewModelTest")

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
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
  }

  @Test
  fun `test yaml in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.Physical::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml appeared in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
    dispatchAllTasksOnUi()

    createPhysicalConfigFile()

    val newConfigState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filter { it !== configState }.first()
    Assertions.assertThat(newConfigState).isNotNull
    Assertions.assertThat(newConfigState!!.ciConfigFileState).isNotNull
    Assertions.assertThat(newConfigState.ciConfigFileState).isInstanceOf(CIConfigFileState.Physical::class.java)
    Assertions.assertThat(newConfigState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml disappeared in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.Physical::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)

    dispatchAllTasksOnUi()

    deletePhysicalConfigFile()

    val newConfigState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filter { it !== configState }.first()
    Assertions.assertThat(newConfigState).isNotNull
    Assertions.assertThat(newConfigState!!.ciConfigFileState).isNotNull
    Assertions.assertThat(newConfigState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
  }

  @Test
  fun `test write inMemory`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)

    val nullFile = physicalConfigFile()
    Assertions.assertThat(nullFile).isNull()

    configState.ciConfigFileState.writeFile()

    val physicalConfigFile = physicalConfigFile()
    Assertions.assertThat(physicalConfigFile).isNotNull
    Assertions.assertThat(physicalConfigFile?.readText()).isEqualTo(expectedText)
  }

  @Test
  fun `test finishProviderFlow`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)

    val nullFile = physicalConfigFile()
    Assertions.assertThat(nullFile).isNull()

    val action = viewModel.finishProviderFlow.first()
    Assertions.assertThat(action).isNotNull

    qodanaFixture.assertSingleNotificationWithMessage("Qodana will monitor code quality when changes are pushed to the remote") {
      action!!()
    }

    val physicalConfigFile = physicalConfigFile()
    Assertions.assertThat(physicalConfigFile).isNotNull
    Assertions.assertThat(physicalConfigFile?.readText()).isEqualTo(expectedText)
  }

  @Test
  fun `test setting git branches`(): Unit = runDispatchingOnUi {
    val projectVcsDataProviderWithBranches = ProjectVcsDataProviderMock(
      projectBranches = listOf("main", "dev", "another"),
      currentBranch = "test-branch"
    )
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, projectVcsDataProviderWithBranches)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)

    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml in project with another step`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml in project with another branch`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml in project with another definitions`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml in project without branches`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test yaml in project without pipelines`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test sarif baseline in project`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemory::class.java)

    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test banner visible`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupBitbucketCIViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)
    dispatchAllTasksOnUi()

    var banner: BannerContentProvider? = null

    qodanaFixture.scope.launch(QodanaDispatchers.Default) {
      viewModel.baseSetupCIViewModel.bannerContentProviderFlow.collect {
        banner = it
      }
    }

    dispatchAllTasksOnUi()
    Assertions.assertThat(banner).isNotNull
  }

  private val expectedText: String
    get() = qodanaFixture.fixture.tempDirFixture.getFile("expected.yml")?.readText() ?: ""

  private fun physicalConfigFile(): VirtualFile? {
    return qodanaFixture.fixture.tempDirFixture.getFile("bitbucket-pipelines.yml")
  }

  private suspend fun createPhysicalConfigFile() {
    edtWriteAction {
      qodanaFixture.fixture.tempDirFixture.createFile("bitbucket-pipelines.yml", expectedText)
    }
  }

  private suspend fun deletePhysicalConfigFile() {
    edtWriteAction {
      qodanaFixture.fixture.tempDirFixture.getFile("bitbucket-pipelines.yml")!!.delete(this)
    }
  }
}