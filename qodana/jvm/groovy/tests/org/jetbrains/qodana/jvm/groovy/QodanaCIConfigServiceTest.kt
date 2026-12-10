package org.jetbrains.qodana.jvm.groovy

import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.assertions.Assertions.assertThat
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import org.jetbrains.qodana.QODANA_TEST_DATA_BASE_PATH
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.runDispatchingOnUi
import org.jetbrains.qodana.ui.ci.CIFile
import org.jetbrains.qodana.ui.ci.providers.jenkins.JenkinsCIFileChecker
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestDataPath($$"$PROJECT_ROOT/contrib/qodana/core/test-data/QodanaCIConfigServiceTest")
@TestApplication
class QodanaCIConfigServiceTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture, "$QODANA_TEST_DATA_BASE_PATH/QodanaCIConfigServiceTest")

  @BeforeEach
  fun setUp() {
    setUpProject()
  }

  private fun setUpProject() {
    invokeAndWaitIfNeeded {
      qodanaFixture.copyProjectTestData(qodanaFixture.getTestName(true).trim())
    }
  }

  @Test
  fun `test jenkins file with qodana`(): Unit = runDispatchingOnUi {
    val checker = JenkinsCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isNotNull
    assertThat(presentFile).isInstanceOf(CIFile.ExistingWithQodana::class.java)
  }

  @Test
  fun `test jenkins file without qodana`(): Unit = runDispatchingOnUi {
    val checker = JenkinsCIFileChecker(qodanaFixture.project, qodanaFixture.scope)
    val presentFile = checker.ciFileFlow.filter { it !is CIFile.NotInitialized }.first()

    assertThat(presentFile).isNotNull
    assertThat(presentFile).isInstanceOf(CIFile.ExistingSingleInstance::class.java)
  }
}