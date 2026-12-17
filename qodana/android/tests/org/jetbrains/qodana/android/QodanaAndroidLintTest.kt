package org.jetbrains.qodana.android

import com.android.tools.idea.util.CommonAndroidUtil
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.PluginPathManager
import com.intellij.openapi.project.Project
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.replaceService
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Path

@TestDataPath($$"$PROJECT_ROOT/contrib/qodana/android/test-data/QodanaAndroidLintTest")
@TestApplication
class QodanaAndroidLintTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(
    projectFixture,
    testData = Path.of(PluginPathManager.getPluginHomePath("qodana"), "android", "test-data"),
    testDataBasePath = { testClass, _ -> Path.of(testClass.simpleName) },
  )

  @BeforeEach
  fun setUp() {
    ApplicationManager.getApplication().replaceService(CommonAndroidUtil::class.java, object : CommonAndroidUtil() {
      override fun isAndroidProject(project: Project): Boolean = true
    }, qodana.testRootDisposable)
  }

  @Test
  fun `test project scope`() {
    qodana.updateQodanaConfig {
      it.copy(profile = QodanaProfileConfig.named("qodana.single:AndroidLintUseValueOf"))
    }
    qodana.runAnalysis()
    assertUseValueOfResults("test-module/excluded/Boxing.java:5", "test-module/included/Boxing.java:5")
  }

  @Test
  fun `test directory scope`() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:AndroidLintUseValueOf"),
        onlyDirectory = Path.of("test-module", "included"),
      )
    }
    qodana.runAnalysis()
    assertUseValueOfResults("test-module/included/Boxing.java:5")
  }

  private fun assertUseValueOfResults(vararg expectedLocations: String) {
    qodana.assertSarifExitCode(0)
    qodana.assertSarifResultLocations(*expectedLocations)
    assertEquals(List(expectedLocations.size) { "AndroidLintUseValueOf" }, qodana.manager.sarifRun.results.map { it.ruleId })
  }
}
