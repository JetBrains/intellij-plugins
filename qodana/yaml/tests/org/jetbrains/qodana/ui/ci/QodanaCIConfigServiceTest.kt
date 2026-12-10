package org.jetbrains.qodana.ui.ci

import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.testFramework.ExtensionTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.qodana.QODANA_TEST_DATA_BASE_PATH
import org.jetbrains.qodana.dispatchAllTasksOnUi
import org.jetbrains.qodana.extensions.ci.JenkinsConfigHandler
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.reinstansiateService
import org.jetbrains.qodana.runDispatchingOnUi
import org.jetbrains.qodana.ui.ci.providers.azure.AzurePipelinesCIFileChecker
import org.jetbrains.qodana.ui.ci.providers.bitbucket.BitbucketCIFIleChecker
import org.jetbrains.qodana.ui.ci.providers.circleci.CircleCIFileChecker
import org.jetbrains.qodana.ui.ci.providers.github.GitHubCIFileChecker
import org.jetbrains.qodana.ui.ci.providers.gitlab.GitLabCIFileChecker
import org.jetbrains.qodana.ui.ci.providers.jenkins.JenkinsCIFileChecker
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestDataPath($$"$PROJECT_ROOT/contrib/qodana/core/test-data/QodanaCIConfigServiceTest")
@TestApplication
class QodanaCIConfigServiceTest {
  private val projectFixture = projectFixture(openAfterCreation = true)

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture, "$QODANA_TEST_DATA_BASE_PATH/QodanaCIConfigServiceTest")

  @BeforeEach
  fun setUp() {
    setUpProject()
    qodanaFixture.reinstansiateService(qodanaFixture.project, QodanaCIConfigService(qodanaFixture.project, qodanaFixture.scope))
  }

  private fun setUpProject() {
    invokeAndWaitIfNeeded {
      qodanaFixture.copyProjectTestData(qodanaFixture.getTestName(true).trim())
    }
  }

  @Test
  fun `test config service`(): Unit = runDispatchingOnUi {
    ExtensionTestUtil.maskExtensions(JenkinsConfigHandler.EP_NAME, listOf(), qodanaFixture.testRootDisposable)

    val service = QodanaCIConfigService.getInstance(qodanaFixture.project)
    val presentFile = service.presentCIFile.filterNotNull().first()

    assertThat(presentFile.path).contains(".gitlab-ci.yml")

    dispatchAllTasksOnUi()
    deletePhysicalConfigYml(".gitlab-ci.yml")

    val newCiFile = service.presentCIFile.filter { it !== presentFile }.first()
    assertThat(newCiFile).isNull()

    val text = """
      pipeline {
          environment {
              QODANA_TOKEN=credentials('qodana-token')
          }
          agent {
              docker {
                  args '''
                    -v "{$}{WORKSPACE}":/data/project
                    --entrypoint=""
                    '''
                  image 'jetbrains/qodana-<linter>'
              }
          }
          stages {
              stage('Qodana') {
                  steps {
                      sh '''qodana'''
                  }
              }
          }
      }
    """.trimIndent()

    dispatchAllTasksOnUi()
    createPhysicalConfigYml("Jenkinsfile", text)

    val lastCiFile = service.presentCIFile.filter { it !== newCiFile }.first()
    assertThat(lastCiFile!!.path).contains("Jenkinsfile")
  }

  @Test
  fun `test gitlab file with qodana old`(): Unit = runDispatchingOnUi {
    val checker = GitLabCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingWithQodana::class.java)
  }

  @Test
  fun `test gitlab file with qodana`(): Unit = runDispatchingOnUi {
    val checker = GitLabCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingWithQodana::class.java)
  }

  @Test
  fun `test gitlab file without qodana`(): Unit = runDispatchingOnUi {
    val checker = GitLabCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingSingleInstance::class.java)
  }

  @Test
  fun `test gitlab no file`(): Unit = runDispatchingOnUi {
    val checker = GitLabCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.NotExisting::class.java)
  }

  @Test
  fun `test github file with qodana`(): Unit = runDispatchingOnUi {
    val checker = GitHubCIFileChecker(qodanaFixture.project)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingWithQodana::class.java)
  }

  @Test
  fun `test github file without qodana`(): Unit = runDispatchingOnUi {
    val checker = GitHubCIFileChecker(qodanaFixture.project)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingMultipleInstances::class.java)
  }

  @Test
  fun `test github no file`(): Unit = runDispatchingOnUi {
    val checker = GitHubCIFileChecker(qodanaFixture.project)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.NotExisting::class.java)
  }

  @Test
  fun `test jenkins file without qodana dummy`(): Unit = runDispatchingOnUi {
    ExtensionTestUtil.maskExtensions(JenkinsConfigHandler.EP_NAME, listOf(), qodanaFixture.testRootDisposable)

    val checker = JenkinsCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingSingleInstance::class.java)
  }

  @Test
  fun `test jenkins no file`(): Unit = runDispatchingOnUi {
    val checker = JenkinsCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.NotExisting::class.java)
  }

  @Test
  fun `test azure file with qodana`(): Unit = runDispatchingOnUi {
    val checker = AzurePipelinesCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingWithQodana::class.java)
  }

  @Test
  fun `test azure file without qodana`(): Unit = runDispatchingOnUi {
    val checker = AzurePipelinesCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingSingleInstance::class.java)
  }

  @Test
  fun `test azure no file`(): Unit = runDispatchingOnUi {
    val checker = AzurePipelinesCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.NotExisting::class.java)
  }

  @Test
  fun `test circleci file with qodana`(): Unit = runDispatchingOnUi {
    val checker = CircleCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingWithQodana::class.java)
  }

  @Test
  fun `test circleci file without qodana`(): Unit = runDispatchingOnUi {
    val checker = CircleCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingSingleInstance::class.java)
  }

  @Test
  fun `test circleci no file`(): Unit = runDispatchingOnUi {
    val checker = CircleCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.NotExisting::class.java)
  }

  @Test
  fun `test bitbucket file with qodana`(): Unit = runDispatchingOnUi {
    val checker = BitbucketCIFIleChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingWithQodana::class.java)
  }

  @Test
  fun `test bitbucket file without qodana`(): Unit = runDispatchingOnUi {
    val checker = BitbucketCIFIleChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.ExistingSingleInstance::class.java)
  }

  @Test
  fun `test bitbucket no file`(): Unit = runDispatchingOnUi {
    val checker = BitbucketCIFIleChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isInstanceOf(CIFile.NotExisting::class.java)
  }

  private fun createPhysicalConfigYml(name: String, expectedText: String) {
    qodanaFixture.fixture.tempDirFixture.createFile(name, expectedText)
  }

  private suspend fun deletePhysicalConfigYml(name: String) {
    edtWriteAction {
      qodanaFixture.fixture.tempDirFixture.getFile(name)!!.delete(this)
    }
  }
}