package org.jetbrains.qodana.ui.ci

import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.openapi.vfs.readText
import com.intellij.testFramework.EditorTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.qodana.QODANA_TEST_DATA_BASE_PATH
import org.jetbrains.qodana.coroutines.QodanaDispatchers
import org.jetbrains.qodana.dispatchAllTasksOnUi
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.report.BannerContentProvider
import org.jetbrains.qodana.runDispatchingOnUi
import org.jetbrains.qodana.ui.ProjectVcsDataProviderMock
import org.jetbrains.qodana.ui.ci.providers.teamcity.SetupTeamcityDslViewModel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.io.path.Path

@TestDataPath($$"$PROJECT_ROOT/contrib/qodana/core/test-data/SetupTeamcityDslViewModelTest")
@TestApplication
class SetupTeamcityDslViewModelTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture, "$QODANA_TEST_DATA_BASE_PATH/SetupTeamcityDslViewModelTest")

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
  fun `test simple snippet`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupTeamcityDslViewModel(path, qodanaFixture.project, qodanaFixture.scope, ProjectVcsDataProviderMock())

    val editor = viewModel.configEditorDeferred.await()

    assertThat(editor.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test right vcs provider`(): Unit = runDispatchingOnUi {
    val projectVcsDataProviderMock = ProjectVcsDataProviderMock(
      originUrl = "https://test-git.com/test-project.git",
      projectBranches = listOf("main", "dev", "another"),
      currentBranch = "test-branch"
    )
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupTeamcityDslViewModel(path, qodanaFixture.project, qodanaFixture.scope, projectVcsDataProviderMock)

    val editor = viewModel.configEditorDeferred.await()

    assertThat(editor.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test sarif baseline in project`(): Unit = runDispatchingOnUi {
    val projectVcsDataProviderMock = ProjectVcsDataProviderMock(
      originUrl = "https://test-git.com/test-project.git",
      projectBranches = listOf("main", "dev", "another"),
      currentBranch = "test-branch"
    )
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupTeamcityDslViewModel(path, qodanaFixture.project, qodanaFixture.scope, projectVcsDataProviderMock)

    val editor = viewModel.configEditorDeferred.await()

    assertThat(editor.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test master branch in vcs provider`(): Unit = runDispatchingOnUi {
    val projectVcsDataProviderMock = ProjectVcsDataProviderMock(
      originUrl = "https://test-git.com/test-project.git",
      projectBranches = listOf("dev", "release", "another"),
      currentBranch = "master"
    )
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupTeamcityDslViewModel(path, qodanaFixture.project, qodanaFixture.scope, projectVcsDataProviderMock)

    val editor = viewModel.configEditorDeferred.await()

    assertThat(editor.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test banner visible`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupTeamcityDslViewModel(path, qodanaFixture.project, qodanaFixture.scope, ProjectVcsDataProviderMock())

    var banner: BannerContentProvider? = null

    qodanaFixture.scope.launch(QodanaDispatchers.Default) {
      viewModel.bannerContentProviderFlow.collect {
        banner = it
      }
    }

    dispatchAllTasksOnUi()
    assertThat(banner).isNotNull
  }


  private val expectedText: String
    get() = qodanaFixture.fixture.tempDirFixture.getFile("expected.kts")?.readText() ?: ""
}