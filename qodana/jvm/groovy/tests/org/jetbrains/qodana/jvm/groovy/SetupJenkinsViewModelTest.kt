package org.jetbrains.qodana.jvm.groovy

import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.readText
import com.intellij.testFramework.EditorTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.assertj.core.api.Assertions
import org.jetbrains.qodana.QODANA_TEST_DATA_BASE_PATH
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.runDispatchingOnUi
import org.jetbrains.qodana.ui.ProjectVcsDataProviderMock
import org.jetbrains.qodana.ui.ci.providers.CIConfigFileState
import org.jetbrains.qodana.ui.ci.providers.jenkins.SetupJenkinsViewModel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.io.path.Path

@TestDataPath($$"$PROJECT_ROOT/contrib/qodana/core/test-data/SetupJenkinsViewModelTest")
@TestApplication
class SetupJenkinsViewModelTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture, "$QODANA_TEST_DATA_BASE_PATH/SetupJenkinsViewModelTest")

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
  fun `test config file in project without qodana section`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupJenkinsViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)
    Assertions.assertThat(configState.ciConfigFileState.document.text).isEqualTo(expectedText)
  }

  @Test
  fun `test update inMemoryPatch config`(): Unit = runDispatchingOnUi {
    val path = Path(qodanaFixture.fixture.tempDirFixture.tempDirPath)
    val viewModel = SetupJenkinsViewModel(path, qodanaFixture.project, qodanaFixture.scope, emptyProjectVcsDataProvider)

    val configState = viewModel.baseSetupCIViewModel.configEditorStateFlow.filterNotNull().first()
    Assertions.assertThat(configState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isNotNull
    Assertions.assertThat(configState.ciConfigFileState).isInstanceOf(CIConfigFileState.InMemoryPatchOfPhysicalFile::class.java)

    configState.ciConfigFileState.writeFile()

    val physicalConfigFile = physicalConfigFile()
    Assertions.assertThat(physicalConfigFile).isNotNull
    Assertions.assertThat(physicalConfigFile?.readText()).isEqualTo(expectedText)
  }

  private val expectedText: String
    get() = qodanaFixture.fixture.tempDirFixture.getFile("expected")?.readText() ?: ""

  private fun physicalConfigFile(): VirtualFile? {
    return qodanaFixture.fixture.tempDirFixture.getFile("Jenkinsfile")
  }
}