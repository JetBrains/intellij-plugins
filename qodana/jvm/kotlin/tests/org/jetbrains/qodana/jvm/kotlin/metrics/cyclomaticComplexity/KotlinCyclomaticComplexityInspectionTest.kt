package org.jetbrains.qodana.jvm.kotlin.metrics.cyclomaticComplexity

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.replaceService
import com.intellij.util.application
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.cloud.api.IjQDCloudClientProvider
import org.jetbrains.qodana.cloud.api.IjQDCloudClientProviderTestImpl
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/KotlinCyclomaticComplexityInspectionTest")
@TestApplication
class KotlinCyclomaticComplexityInspectionTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "kotlin", "test-data"))

  @BeforeEach
  fun setUp() {
    application.replaceService(IjQDCloudClientProvider::class.java, IjQDCloudClientProviderTestImpl(), qodana.testRootDisposable)
    qodana.manager.registerEmbeddedProfilesTestProvider()
  }

  @Test
  fun testAnonymousObjects() = executeTest()

  @Test
  fun testCatch() = executeTest()

  @Test
  fun testClassInitializer() = executeTest()

  @Test
  fun testDoWhile() = executeTest()

  @Test
  fun testFor() = executeTest()

  @Test
  fun testIf() = executeTest()

  @Test
  fun testLambdaFunctions() = executeTest()

  @Test
  fun testLogicalOrAnd() = executeTest()

  @Test
  fun testNestedClasses() = executeTest()

  @Test
  fun testNestedFunctions() = executeTest()

  @Test
  fun testSafeCall() = executeTest()

  @Test
  fun testSafeCast() = executeTest()

  @Test
  fun testSecondaryConstructor() = executeTest()

  @Test
  fun testWhen() = executeTest()

  @Test
  fun testWhile() = executeTest()

  private fun executeTest() {
    runBlocking {
      setUpProfile()
      qodana.runAnalysis()
      qodana.assertSarifResults()
    }
  }

  private fun setUpProfile() {
    qodana.updateQodanaConfig {
      it.copy(profile = QodanaProfileConfig.named("qodana.single:CyclomaticComplexityInspection"))
    }
  }
}