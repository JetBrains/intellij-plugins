package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.application.PathManager
import com.intellij.openapi.util.io.FileUtil
import com.intellij.profile.codeInspection.InspectionProfileManager
import com.intellij.profile.codeInspection.PROFILE_DIR
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.qodana.sarif.model.Level
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.qodana.staticAnalysis.ConfigTester
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.LoadedProfile
import org.jetbrains.qodana.staticAnalysis.registerDynamicExternalInspectionsInTests
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import java.io.File
import java.nio.file.Path
import kotlin.io.path.absolutePathString

@TestApplication
class QodanaRunnerProfileProcessing {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture)

  private val testConfigureObject = ConfigTester()
  @BeforeEach
  fun setUp() {
    qodana.manager.registerEmbeddedProfilesTestProvider()
    registerDynamicExternalInspectionsInTests(testConfigureObject, qodana.testRootDisposable)
  }

  @Test
  fun `import default settings`() {
    assertEquals(false, testConfigureObject.configured)
    assertEquals(false, testConfigureObject.deconfigured)
    qodana.runAnalysis()
    qodana.assertSarifEnabledRules("inspection-1", "inspection-2", "inspection-3")
    val allRules = qodana.manager.sarifRun.tool.extensions.flatMap { it.rules }
    val rulesToLevels = allRules.associate { it.id to it.defaultConfiguration.level }
    assertEquals(Level.WARNING, rulesToLevels["inspection-1"])
    assertEquals(Level.WARNING, rulesToLevels["inspection-3"])
    assertEquals(true, testConfigureObject.configured)
    assertEquals(true, testConfigureObject.deconfigured)
  }

  @Test
  fun `import custom settings`() {
    qodana.runAnalysis()
    qodana.assertSarifEnabledRules("inspection-1", "inspection-3")
    val allRules = qodana.manager.sarifRun.tool.extensions.flatMap { it.rules }
    val rulesToLevels = allRules.associate { it.id to it.defaultConfiguration.level }
    assertEquals(Level.WARNING, rulesToLevels["inspection-1"])
    assertEquals(Level.ERROR, rulesToLevels["inspection-3"])
  }

  @Test
  fun `embedded profile`() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.starter")
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifEnabledRules("inspection-1", "inspection-3")
    val allRules = qodana.manager.sarifRun.tool.extensions.flatMap { it.rules }
    val rulesToLevels = allRules.associate { it.id to it.defaultConfiguration.level }
    assertEquals(Level.WARNING, rulesToLevels["inspection-1"])
    assertEquals(Level.ERROR, rulesToLevels["inspection-3"])
  }

  @Test
  fun `project profile`() {
    copyProjectProfiles()
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.project"),
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifEnabledRules("inspection-1", "inspection-3")
  }

  @Test
  fun `application profile`() {
    runWithIdeaApplicationProfiles {
      qodana.updateQodanaConfig {
        it.copy(
          profile = QodanaProfileConfig.named("qodana.application"),
        )
      }
      qodana.runAnalysis()
      qodana.assertSarifEnabledRules("inspection-1", "inspection-3")
    }
  }

  @Test
  fun `single tool`() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:inspection-1"),
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifEnabledRules("inspection-1")
  }

  @Test
  fun `empty profile`() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("empty"),
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifEnabledRules()
  }

  @Test
  fun `default profile`() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("Default"),
      )
    }
    qodana.runAnalysis()
    assertThat(getEnabledRules()).contains("inspection-1", "inspection-2", "inspection-3")
  }

  @Test
  fun `profile locked with single inspection`() {
    qodana.runAnalysis()
    assertThat(getEnabledRules()).contains("inspection-1")
  }

  @Test
  fun `profile not locked`() {
    qodana.runAnalysis()
    assertThat(getEnabledRules()).contains("inspection-1", "inspection-2", "inspection-3")
  }

  @Test
  fun `profile manager test`() {
    runWithIdeaApplicationProfiles {
      copyProjectProfiles()
      assertDoesNotThrow { loadProfileByName("Default") }
      assertDoesNotThrow { loadProfileByName("Project Default") }

      assertDoesNotThrow { loadProfileByName("qodana.application") }
      assertDoesNotThrow { loadProfileByName("qodana.project") }

      assertThrows(QodanaConfigurationException::class.java) { loadProfileByName("default") }
      assertThrows(QodanaConfigurationException::class.java) { loadProfileByName("ProjectDefault") }

      assertDoesNotThrow { loadProfileByName("qodana.sanity") }
      assertDoesNotThrow { loadProfileByName("qodana.recommended") }
      assertDoesNotThrow { loadProfileByName("qodana.starter") }
      assertDoesNotThrow { loadProfileByName("qodana.starter.old") }
      assertDoesNotThrow { loadProfileByName("qodana.recommended.old") }
    }
  }

  @Test
  fun `config applied`() {
    qodana.updateQodanaConfig {
      it.copy(
        exclude = listOf(
          InspectScope("inspection-1", listOf("test-module/C.java", "test-module/D.java")),
          InspectScope("inspection-3", listOf("test-module/B.java", "test-module/C.java"))
        ),
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifEnabledRules("inspection-1", "inspection-2", "inspection-3")
    // 1 - B, 2 - B, C, D, 3 - D
    qodana.assertSarifResults()
  }

  @Test
  fun `external tool in yaml`() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.fromPath(qodana.getTestDataPath("inspection-profile.yaml").absolutePathString()),
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifEnabledRules("inspection-1", "inspection-3")
  }

  private fun loadProfileByName(name: String): LoadedProfile {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named(name)
      )
    }
    return qodana.loadInspectionProfile()
  }

  private fun getEnabledRules(): List<String> {
    val allRules = qodana.manager.sarifRun.tool.extensions.flatMap { it.rules }
    return allRules.filter { it.defaultConfiguration.enabled }.map { it.id }
  }

  private fun copyProjectProfiles() {
    val dir = Path.of(javaClass.simpleName, PROFILE_DIR)
    val sourceDirectory = qodana.testData.resolve(dir).toFile()
    val targetDir = qodana.qodanaConfig.projectPath.resolve(".$PROFILE_DIR").toFile()
    FileUtil.createDirectory(targetDir)
    FileUtil.copyDir(sourceDirectory, targetDir, null)
  }

  private fun runWithIdeaApplicationProfiles(action: () -> Unit) {
    val configPath = copyConfig()
    try {
      action()
    }
    finally {
      removeConfig(configPath)
    }
  }

  private fun copyConfig(): String {
    val dir = Path.of(javaClass.simpleName, "config")
    val sourceDirectory = qodana.testData.resolve(dir).toFile()
    return PathManager.getConfigPath().also {
      FileUtil.copyDir(sourceDirectory, File(it), null)
    }
  }

  private fun removeConfig(dir: String) {
    FileUtil.delete(Path.of(dir, InspectionProfileManager.INSPECTION_DIR))
  }
}
