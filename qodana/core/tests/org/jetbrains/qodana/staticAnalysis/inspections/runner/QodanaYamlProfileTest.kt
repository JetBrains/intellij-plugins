package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.roots.ModuleRootManager
import com.intellij.openapi.roots.SourceFolder
import com.intellij.openapi.roots.TestSourcesFilter
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.profile.providers.QodanaEmbeddedProfile
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.reinstantiateInspectionRelatedServices
import org.junit.Assert
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.io.path.absolutePathString

/**
 * Tests of yaml profile functionality.
 */
@TestDataPath($$"$CONTENT_ROOT/testData/QodanaYamlProfileTest")
@TestApplication
class QodanaYamlProfileTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture)

  @Test
  fun `testYaml profile`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile enable category`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile enable category with similar name`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile ignore`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile ignore 2`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile ignore 3`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile ignore 4`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile ignore 5`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile ignore with global inspection`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile ignore with global inspection 2`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile with include global inspection`(): Unit = runBlocking {
    runYamlTest()
  }

  @Test
  fun `testYaml profile with escape symbols in category`(): Unit = runBlocking {
    val tool = EscapeCategoryTool()
    qodana.registerTool(tool)
    reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
    runYamlTest()
    val rule = qodana.manager.sarifRun.tool.extensions.flatMap { it.rules }.find { it.id == tool.shortName }
    Assert.assertEquals("""Language/A_B/C\/test""", rule?.relationships?.first()?.target?.id)
  }

  @Test
  fun `testYaml profile enable category with escape symbols`(): Unit = runBlocking {
    val tool = EscapeCategoryTool()
    qodana.registerTool(tool)
    reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
    runYamlTest()
    val rule = qodana.manager.sarifRun.tool.extensions.flatMap { it.rules }.find { it.id == tool.shortName }
    Assert.assertEquals("""Language/A_B/C\/test""", rule?.relationships?.first()?.target?.id)
    Assert.assertTrue(rule?.defaultConfiguration?.enabled!!)
  }


  @Test
  fun `testInclude global inspection in qodana-yaml`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.starter"),
        include = listOf(InspectScope("unused"))
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun `testInclude disabled global inspection preserves yaml ignore`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(include = listOf(InspectScope("unused")))
    }

    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.fromPath(qodana.getTestDataPath("inspection-profile.yaml").absolutePathString()),
      )
    }
    qodana.runAnalysis()

    val resultPaths = qodana.manager.sarifRun.results.map { it.locations.single().physicalLocation.artifactLocation.uri }
    Assert.assertTrue(resultPaths.any { it.endsWith("A.java") })
    Assert.assertTrue(resultPaths.any { it.endsWith("B.java") })
    Assert.assertTrue(resultPaths.none { it.endsWith("C.java") })
  }

  @Test
  fun `testInclude inspection in qodana-yaml with path`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.starter"),
        include = listOf(InspectScope("UNUSED_IMPORT", paths = listOf("test-module/A.java")))
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun `testYaml profile ignore test`(): Unit = runBlocking {
    val testFolder = markTestsFolderAsTestSource()
    val testSource = testFolder.file?.findChild("B.java") ?: throw AssertionError()
    assertTrue(TestSourcesFilter.isTestSources(testSource, qodana.project))

    runYamlTest()
  }

  @Test
  fun `testYaml profile ignore test 2`(): Unit = runBlocking {
    val testFolder = markTestsFolderAsTestSource()
    val testSource = testFolder.file?.findChild("B.java") ?: throw AssertionError()
    assertTrue(TestSourcesFilter.isTestSources(testSource, qodana.project))

    runYamlTest()
  }

  @Test
  fun `testYaml profile with inherited ignoring test`(): Unit = runBlocking {
    val testFolder = markTestsFolderAsTestSource()
    val testSource = testFolder.file?.findChild("B.java") ?: throw AssertionError()
    assertTrue(TestSourcesFilter.isTestSources(testSource, qodana.project))

    runYamlTest()
  }

  @Test
  fun `testYaml profile with inherited ignoring test global inspection`(): Unit = runBlocking {
    val testFolder = markTestsFolderAsTestSource()
    val testSource = testFolder.file?.findChild("B.java") ?: throw AssertionError()
    assertTrue(TestSourcesFilter.isTestSources(testSource, qodana.project))

    runYamlTest()
  }

  @Test
  fun `testQodana starter default exclusion`(): Unit = runBlocking {
    markTestsFolderAsTestSource()

    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.starter"),
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun `testQodana recommended default exclusion`(): Unit = runBlocking {
    markTestsFolderAsTestSource()

    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.recommended"),
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }


  @Test
  fun `testYaml profile with old ignores`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        exclude = listOf(InspectScope("ConstantValue")),
      )
    }

    runYamlTest()
  }

  @Test
  fun `testYaml profile with old include`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        include = listOf(InspectScope("ConstantValue"))
      )
    }

    runYamlTest()
  }

  @Test
  fun `testOverride yaml scope with old style`(): Unit = runBlocking {
    markTestsFolderAsTestSource()

    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named(QodanaEmbeddedProfile.QODANA_RECOMMENDED.profileName),
        include = listOf(InspectScope("ConstantValue", paths = listOf("test-module/tests"))),
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  private suspend fun markTestsFolderAsTestSource(): SourceFolder {
    val rootManager = ModuleRootManager.getInstance(qodana.module).modifiableModel
    val contentRoot = rootManager.contentEntries[0]
    val testFolder = contentRoot.addSourceFolder(contentRoot.url + "/tests", true)
    edtWriteAction { rootManager.commit() }
    return testFolder
  }

  private fun runYamlTest(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.fromPath(qodana.getTestDataPath("inspection-profile.yaml").absolutePathString()),
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }
}

class EscapeCategoryTool : LocalInspectionTool() {
  override fun getShortName(): String {
    return "EscapeCategoryTool"
  }

  override fun getGroupDisplayName(): String {
    return "test"
  }

  override fun getGroupPath(): Array<String> {
    return arrayOf("Language", "A/B", """C\""")
  }
}
