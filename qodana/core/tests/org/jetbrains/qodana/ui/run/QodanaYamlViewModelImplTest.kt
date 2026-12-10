package org.jetbrains.qodana.ui.run

import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.readText
import com.intellij.platform.util.coroutines.childScope
import com.intellij.testFramework.EditorTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.intellij.lang.annotations.Language
import org.jetbrains.qodana.QODANA_TEST_DATA_BASE_PATH
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileYamlConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaYamlConfig
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Language("YAML")
private val EXPECTED_VALID_PHYSICAL_YAML_CONTENT = """
  version: 1.0
  profile:
    name: qodana.starter
""".trimIndent()

@OptIn(ExperimentalCoroutinesApi::class)
@TestDataPath($$"$PROJECT_ROOT/contrib/qodana/core/test-data/QodanaYamlViewModelImplTest")
@TestApplication
class QodanaYamlViewModelImplTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture, "$QODANA_TEST_DATA_BASE_PATH/QodanaYamlViewModelImplTest")

  private val expectedValidYamlConfig = QodanaYamlConfig(
    version = "1.0",
    profile = QodanaProfileYamlConfig(name = "qodana.starter"),
  )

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
    // releasing of editors in non-cancellable section of coroutine doesn't correspond to .cancelAndJoin on coroutine job,
    // so we release editors explicitly here
    EditorTestUtil.releaseAllEditors()
  }

  @Test
  fun `test no yaml in project`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isFalse
  }

  @Test
  fun `test yaml in project`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isTrue
    assertThat(yamlState.document.text).isEqualTo(EXPECTED_VALID_PHYSICAL_YAML_CONTENT)
  }

  @Test
  fun `test yml in project`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isTrue
    assertThat(yamlState.document.text).isEqualTo(EXPECTED_VALID_PHYSICAL_YAML_CONTENT)
  }

  @Test
  fun `test yaml appeared in project`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isFalse

    createPhysicalQodanaYaml()

    val newYamlState = viewModel.yamlStateFlow.filter { it !== yamlState }.first()
    assertThat(newYamlState).isNotNull
    assertThat(newYamlState!!.isPhysical).isTrue
    assertThat(newYamlState.document.text).isEqualTo(EXPECTED_VALID_PHYSICAL_YAML_CONTENT)
  }

  @Test
  fun `test yaml disappeared in project`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isTrue
    assertThat(yamlState.document.text).isEqualTo(EXPECTED_VALID_PHYSICAL_YAML_CONTENT)

    deletePhysicalQodanaYaml()

    val newYamlState = viewModel.yamlStateFlow.filter { it !== yamlState }.first()
    assertThat(newYamlState).isNotNull
    assertThat(newYamlState!!.isPhysical).isFalse
  }

  @Test
  fun `test yml appeared in project`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isFalse

    createPhysicalQodanaYml()

    val newYamlState = viewModel.yamlStateFlow.filter { it !== yamlState }.first()
    assertThat(newYamlState).isNotNull
    assertThat(newYamlState!!.isPhysical).isTrue
    assertThat(newYamlState.document.text).isEqualTo(EXPECTED_VALID_PHYSICAL_YAML_CONTENT)
  }

  @Test
  fun `test yml disappeared in project`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isTrue
    assertThat(yamlState.document.text).isEqualTo(EXPECTED_VALID_PHYSICAL_YAML_CONTENT)

    deletePhysicalQodanaYml()

    val newYamlState = viewModel.yamlStateFlow.filter { it !== yamlState }.first()
    assertThat(newYamlState).isNotNull
    assertThat(newYamlState!!.isPhysical).isFalse
  }

  @Test
  fun `test parse valid in memory yaml`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isFalse

    var error: QodanaYamlViewModel.ParseResult.Error? = null
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.yamlValidationErrorFlow.collect {
        error = it
      }
    }

    val parseResult = viewModel.parseQodanaYaml().await() as QodanaYamlViewModel.ParseResult.Valid
    assertThat(parseResult.yamlConfig).isEqualTo(expectedValidYamlConfig)
    testScheduler.advanceUntilIdle()
    assertThat(error).isNull()
  }

  @Test
  fun `test parse invalid in memory yaml`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isFalse

    var errorFromErrorFlow: QodanaYamlViewModel.ParseResult.Error? = null
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.yamlValidationErrorFlow.collect {
        errorFromErrorFlow = it
      }
    }

    WriteCommandAction.runWriteCommandAction(qodanaFixture.project) {
      yamlState.document.insertString(0, "\n invalid yaml text")
    }

    val errorFromValidation = viewModel.parseQodanaYaml().await() as QodanaYamlViewModel.ParseResult.Error
    testScheduler.advanceUntilIdle()
    assertThat(errorFromValidation).isEqualTo(errorFromErrorFlow)
  }

  @Test
  fun `test parse valid physical yaml`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isTrue

    var error: QodanaYamlViewModel.ParseResult.Error? = null
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.yamlValidationErrorFlow.collect {
        error = it
      }
    }

    val parseResult = viewModel.parseQodanaYaml().await() as QodanaYamlViewModel.ParseResult.Valid
    assertThat(parseResult.yamlConfig).isEqualTo(expectedValidYamlConfig)
    testScheduler.advanceUntilIdle()
    assertThat(error).isNull()
  }

  @Test
  fun `test parse invalid physical yaml`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isTrue

    var errorFromErrorFlow: QodanaYamlViewModel.ParseResult.Error? = null
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.yamlValidationErrorFlow.collect {
        errorFromErrorFlow = it
      }
    }

    val errorFromValidation = viewModel.parseQodanaYaml().await() as QodanaYamlViewModel.ParseResult.Error
    testScheduler.advanceUntilIdle()
    assertThat(errorFromValidation).isEqualTo(errorFromErrorFlow)
  }

  @Test
  fun `test parse valid physical yaml with imports`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isTrue

    var error: QodanaYamlViewModel.ParseResult.Error? = null
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.yamlValidationErrorFlow.collect {
        error = it
      }
    }

    val parseResult = viewModel.parseQodanaYaml().await() as QodanaYamlViewModel.ParseResult.Valid

    val expectedSeverityThresholds = expectedValidYamlConfig.failureConditions.severityThresholds.copy(any = 0)
    val expectedConfig = expectedValidYamlConfig.copy(
      failureConditions = expectedValidYamlConfig.failureConditions.copy(
        severityThresholds = expectedSeverityThresholds
      )
    )

    assertThat(parseResult.yamlConfig).isEqualTo(expectedConfig)
    testScheduler.advanceUntilIdle()
    assertThat(error).isNull()
  }

  @Test
  fun `test parse invalid physical yaml not existing imports`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isTrue

    var errorFromErrorFlow: QodanaYamlViewModel.ParseResult.Error? = null
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.yamlValidationErrorFlow.collect {
        errorFromErrorFlow = it
      }
    }

    val errorFromValidation = viewModel.parseQodanaYaml().await() as QodanaYamlViewModel.ParseResult.Error
    testScheduler.advanceUntilIdle()
    assertThat(errorFromValidation).isEqualTo(errorFromErrorFlow)
  }

  @Test
  fun `test parse happens on viewModel scope`(): Unit = runTest {
    val viewModelScope = backgroundScope.childScope()
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, viewModelScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isFalse

    viewModelScope.coroutineContext.job.cancelAndJoin()

    val parseJob = viewModel.parseQodanaYaml()
    assertThat(parseJob.isCancelled).isTrue
  }

  @Test
  fun `test write in memory yaml`(): Unit = runTest {
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, backgroundScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isFalse

    val writtenYamlPath = viewModel.writeQodanaYamlIfNeeded().await()

    assertThat(writtenYamlPath).isNotNull
    val physicalQodanaYamlVirtualFile = physicalQodanaYaml()!!
    assertThat(writtenYamlPath).isEqualTo(physicalQodanaYamlVirtualFile.toNioPath())
    assertThat(physicalQodanaYamlVirtualFile.readText()).isEqualTo(yamlState.document.text)
  }

  @Test
  fun `test write yaml happens not on viewModel scope`(): Unit = runTest {
    val viewModelScope = backgroundScope.childScope()
    val viewModel = QodanaYamlViewModelImpl(qodanaFixture.project, viewModelScope)

    val yamlState = viewModel.yamlStateFlow.filterNotNull().first()
    assertThat(yamlState).isNotNull
    assertThat(yamlState.isPhysical).isFalse

    viewModelScope.coroutineContext.job.cancelAndJoin()
    val writtenYamlPath = viewModel.writeQodanaYamlIfNeeded().await()

    assertThat(writtenYamlPath).isNotNull
    val physicalQodanaYamlVirtualFile = physicalQodanaYaml()!!
    assertThat(writtenYamlPath).isEqualTo(physicalQodanaYamlVirtualFile.toNioPath())
    assertThat(physicalQodanaYamlVirtualFile.readText()).isEqualTo(yamlState.document.text)
  }

  private fun physicalQodanaYaml(): VirtualFile? {
    return qodanaFixture.fixture.tempDirFixture.getFile("qodana.yaml")
  }

  private fun createPhysicalQodanaYaml() {
    qodanaFixture.fixture.tempDirFixture.createFile("qodana.yaml", EXPECTED_VALID_PHYSICAL_YAML_CONTENT)
  }

  private fun createPhysicalQodanaYml() {
    qodanaFixture.fixture.tempDirFixture.createFile("qodana.yml", EXPECTED_VALID_PHYSICAL_YAML_CONTENT)
  }

  private suspend fun deletePhysicalQodanaYaml() {
    edtWriteAction {
      qodanaFixture.fixture.tempDirFixture.getFile("qodana.yaml")!!.delete(this)
    }
  }

  private suspend fun deletePhysicalQodanaYml() {
    edtWriteAction {
      qodanaFixture.fixture.tempDirFixture.getFile("qodana.yml")!!.delete(this)
    }
  }
}