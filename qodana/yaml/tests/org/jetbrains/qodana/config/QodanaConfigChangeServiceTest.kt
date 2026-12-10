package org.jetbrains.qodana.config

import com.intellij.codeInspection.ex.ProjectInspectionToolRegistrar
import com.intellij.idea.IJIgnore
import com.intellij.openapi.application.ApplicationInfo
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.openapi.vfs.readText
import com.intellij.profile.codeInspection.InspectionProfileLoadUtil
import com.intellij.profile.codeInspection.ProjectInspectionProfileManager
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import com.intellij.testFramework.utils.editor.getVirtualFile
import com.intellij.testFramework.utils.editor.saveToDisk
import org.assertj.core.api.Assertions.assertThat
import org.intellij.lang.annotations.Language
import org.jetbrains.qodana.QODANA_TEST_DATA_BASE_PATH
import org.jetbrains.qodana.dispatchAllTasksOnUi
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.runDispatchingOnUi
import org.jetbrains.qodana.settings.ConfigExcludeItem
import org.jetbrains.qodana.settings.QodanaConfigChangeService
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class QodanaConfigChangeServiceTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture, "$QODANA_TEST_DATA_BASE_PATH/QodanaConfigChangeServiceTest")

  private val configChangeService get() = QodanaConfigChangeService.getInstance(qodanaFixture.project)

  @BeforeEach
  fun setUp() {
    setUpProject()
  }

  private fun setUpProject() {
    invokeAndWaitIfNeeded {
      qodanaFixture.copyProjectTestData(qodanaFixture.getTestName(true).trim())
    }
  }

  private fun doCheck() = runDispatchingOnUi {
    dispatchAllTasksOnUi()
    val expectedQodanaYaml = qodanaFixture.fixture.tempDirFixture.getFile("expected-qodana.yaml")!!

    val virtualFile = configChangeService.getConfigFile()
    assertNotNull(virtualFile)
    val psiFile = qodanaFixture.fixture.psiManager.findFile(virtualFile!!)
    assertNotNull(psiFile)
    val document = PsiDocumentManager.getInstance(qodanaFixture.project).getDocument(psiFile!!)
    assertNotNull(document)
    edtWriteAction {
      document!!.saveToDisk()
    }
    assertThat(document!!.getVirtualFile().readText().replace("\r", ""))
      .isEqualTo(expectedQodanaYaml.readText().replace("\r", "").updateVersion())
  }

  @IJIgnore(issue = "QD-14084")
  @Test
  fun `test config don't exists`(): Unit = runDispatchingOnUi {
    doCheck()
  }

  @Test
  fun `test config exclude don't exists`(): Unit = runDispatchingOnUi {
    doExclude(null, "")
    doCheck()
  }

  @Test
  fun `test exclude inspection`(): Unit = runDispatchingOnUi {
    doExclude("ExcludedInspection", null)
    doCheck()
  }

  @Test
  fun `test exclude multiple inspections`(): Unit = runDispatchingOnUi {
    listOf(
      "ExcludedInspection1",
      "ExcludedInspection2",
      "ExcludedInspection2"
    ).forEach {
      doExclude(it, null)
    }
    doCheck()
  }

  @Test
  fun `test exclude paths`(): Unit = runDispatchingOnUi {
    listOf(
      "excluded/path1",
      "excluded/path2",
      "excluded/path1"
    ).forEach {
      doExclude(null, it)
    }
    doCheck()
  }

  @Test
  fun `test exclude path for inspection`(): Unit = runDispatchingOnUi {
    doExclude("ExcludedInspection", "excluded/path/for/inspection")
    doCheck()
  }

  @Test
  fun `test exclude inspection then path for inspection`(): Unit = runDispatchingOnUi {
    doExclude("ExcludedInspection", null)
    doExclude("ExcludedInspection", "excluded/path/for/inspection")
    doCheck()
  }

  @Test
  fun `test exclude all paths then path`(): Unit = runDispatchingOnUi {
    doExclude(null, "")
    doExclude(null, "excluded/path")
    doCheck()
  }

  @Test
  fun `test exclude all types`(): Unit = runDispatchingOnUi {
    doExclude(null, "excluded/path1")
    doExclude("ExcludedInspection1", null)
    doExclude("ExcludedInspection2", "excluded/path/for/inspection1")
    doExclude("ExcludedInspection3", "excluded/path/for/inspection2")
    doExclude("ExcludedInspection3", "excluded/path/for/inspection3")
    doExclude(null, "excluded/path2")
    doCheck()
  }

  @Test
  fun `test exclude path for inspection then inspection`(): Unit = runDispatchingOnUi {
    doExclude("ExcludedInspection", "excluded/path/for/inspection1")
    doExclude("ExcludedInspection", "excluded/path/for/inspection2")
    doExclude("ExcludedInspection", null)
    doCheck()
  }

  @Test
  fun `test exclude path then path for inspection then all paths`(): Unit = runDispatchingOnUi {
    doExclude(null, "excluded/path")
    doExclude("ExcludedInspection", "excluded/path/for/inspection")
    doExclude(null, "")
    doCheck()
  }

  @Test
  fun `test default generated qodana yaml`(): Unit = runDispatchingOnUi {
    @Language("YAML")
    val expected = """
      #-------------------------------------------------------------------------------#
      #               Qodana analysis is configured by qodana.yaml file               #
      #             https://www.jetbrains.com/help/qodana/qodana-yaml.html            #
      #-------------------------------------------------------------------------------#

      #################################################################################
      #              WARNING: Do not store sensitive information in this file,        #
      #               as its contents will be included in the Qodana report.          #
      #################################################################################
      version: "1.0"
      
      #Specify inspection profile for code analysis
      profile:
        name: qodana.starter
      
      #Enable inspections
      #include:
      #  - name: <SomeEnabledInspectionId>
      
      #Disable inspections
      #exclude:
      #  - name: <SomeDisabledInspectionId>
      #    paths:
      #      - <path/where/not/run/inspection>
      
      #Execute shell command before Qodana execution (Applied in CI/CD pipeline)
      #bootstrap: sh ./prepare-qodana.sh
      
      #Install IDE plugins before Qodana execution (Applied in CI/CD pipeline)
      #plugins:
      #  - id: <plugin.id> #(plugin id can be found at https://plugins.jetbrains.com)
      
      # Quality gate. Will fail the CI/CD pipeline if any condition is not met
      # severityThresholds - configures maximum thresholds for different problem severities
      # testCoverageThresholds - configures minimum code coverage on a whole project and newly added code
      # dependencyLicenses - fails the run on prohibited or unknown dependency licenses
      # Code Coverage is available in Ultimate and Ultimate Plus plans
      #failureConditions:
      #  severityThresholds:
      #    any: 15
      #    critical: 5
      #  testCoverageThresholds:
      #    fresh: 70
      #    total: 50
      #  dependencyLicenses:
      #    failOnProhibited: true
      #    failOnUnknown: false
      
      #Specify Qodana linter for analysis (Applied in CI/CD pipeline)
      linter: jetbrains/qodana-<linter>:LINTER_PLACEHOLDER
      
    """.trimIndent().updateVersion()
    val generated = configChangeService.createDefaultConfigContent()
    assertThat(generated).isEqualTo(expected)
  }

  @Test
  fun `test default generated qodana yaml with custom project profile`(): Unit = runDispatchingOnUi {
    withProjectInspectionProfile("qodana.project.xml") {
      @Language("YAML")
      val expected = """
        #-------------------------------------------------------------------------------#
        #               Qodana analysis is configured by qodana.yaml file               #
        #             https://www.jetbrains.com/help/qodana/qodana-yaml.html            #
        #-------------------------------------------------------------------------------#
  
        #################################################################################
        #              WARNING: Do not store sensitive information in this file,        #
        #               as its contents will be included in the Qodana report.          #
        #################################################################################
        version: "1.0"
        
        #Specify inspection profile for code analysis
        profile:
          name: qodana.project
        
        #Enable inspections
        #include:
        #  - name: <SomeEnabledInspectionId>
        
        #Disable inspections
        #exclude:
        #  - name: <SomeDisabledInspectionId>
        #    paths:
        #      - <path/where/not/run/inspection>
        
        #Execute shell command before Qodana execution (Applied in CI/CD pipeline)
        #bootstrap: sh ./prepare-qodana.sh
        
        #Install IDE plugins before Qodana execution (Applied in CI/CD pipeline)
        #plugins:
        #  - id: <plugin.id> #(plugin id can be found at https://plugins.jetbrains.com)
        
        # Quality gate. Will fail the CI/CD pipeline if any condition is not met
        # severityThresholds - configures maximum thresholds for different problem severities
        # testCoverageThresholds - configures minimum code coverage on a whole project and newly added code
        # dependencyLicenses - fails the run on prohibited or unknown dependency licenses
        # Code Coverage is available in Ultimate and Ultimate Plus plans
        #failureConditions:
        #  severityThresholds:
        #    any: 15
        #    critical: 5
        #  testCoverageThresholds:
        #    fresh: 70
        #    total: 50
        #  dependencyLicenses:
        #    failOnProhibited: true
        #    failOnUnknown: false
        
        #Specify Qodana linter for analysis (Applied in CI/CD pipeline)
        linter: jetbrains/qodana-<linter>:LINTER_PLACEHOLDER
        
      """.trimIndent().updateVersion()
      val generated = configChangeService.createDefaultConfigContent()
      assertThat(generated).isEqualTo(expected)
    }
  }

  @Test
  fun `test default generated qodana yaml with not custom project profile`(): Unit = runDispatchingOnUi {
    withProjectInspectionProfile("qodana.project_default.xml") {
      @Language("YAML")
      val expected = """
        #-------------------------------------------------------------------------------#
        #               Qodana analysis is configured by qodana.yaml file               #
        #             https://www.jetbrains.com/help/qodana/qodana-yaml.html            #
        #-------------------------------------------------------------------------------#
  
        #################################################################################
        #              WARNING: Do not store sensitive information in this file,        #
        #               as its contents will be included in the Qodana report.          #
        #################################################################################
        version: "1.0"
        
        #Specify inspection profile for code analysis
        profile:
          name: qodana.starter
        
        #Enable inspections
        #include:
        #  - name: <SomeEnabledInspectionId>
        
        #Disable inspections
        #exclude:
        #  - name: <SomeDisabledInspectionId>
        #    paths:
        #      - <path/where/not/run/inspection>
        
        #Execute shell command before Qodana execution (Applied in CI/CD pipeline)
        #bootstrap: sh ./prepare-qodana.sh
        
        #Install IDE plugins before Qodana execution (Applied in CI/CD pipeline)
        #plugins:
        #  - id: <plugin.id> #(plugin id can be found at https://plugins.jetbrains.com)
        
        # Quality gate. Will fail the CI/CD pipeline if any condition is not met
        # severityThresholds - configures maximum thresholds for different problem severities
        # testCoverageThresholds - configures minimum code coverage on a whole project and newly added code
        # dependencyLicenses - fails the run on prohibited or unknown dependency licenses
        # Code Coverage is available in Ultimate and Ultimate Plus plans
        #failureConditions:
        #  severityThresholds:
        #    any: 15
        #    critical: 5
        #  testCoverageThresholds:
        #    fresh: 70
        #    total: 50
        #  dependencyLicenses:
        #    failOnProhibited: true
        #    failOnUnknown: false
        
        #Specify Qodana linter for analysis (Applied in CI/CD pipeline)
        linter: jetbrains/qodana-<linter>:LINTER_PLACEHOLDER
        
      """.trimIndent().updateVersion()
      val generated = configChangeService.createDefaultConfigContent()
      assertThat(generated).isEqualTo(expected)
    }
  }

  private suspend fun doExclude(inspectionId: String?, path: String?) {
    configChangeService.excludeData(ConfigExcludeItem(inspectionId, path))
    dispatchAllTasksOnUi()
  }

  private suspend fun withProjectInspectionProfile(filename: String, action: suspend () -> Unit) {
    val profileManager = ProjectInspectionProfileManager.getInstance(qodanaFixture.project)
    val profile = InspectionProfileLoadUtil.load(
      qodanaFixture.fixture.tempDirFixture.getFile(".idea/inspectionProfiles/$filename")!!.toNioPath(),
      ProjectInspectionToolRegistrar.getInstance(qodanaFixture.project),
      profileManager
    )
    profile.isProjectLevel = true
    try {
      profileManager.addProfile(profile)
      profileManager.setCurrentProfile(profile)
      action.invoke()
    } finally {
      profileManager.setCurrentProfile(null)
      profileManager.deleteProfile(profile)
    }
  }

  private fun String.updateVersion(): String {
    val ideMajorVersion = ApplicationInfo.getInstance().majorVersion
    val ideMinorVersion = ApplicationInfo.getInstance().minorVersionMainPart
    return this.replace("LINTER_PLACEHOLDER","${ideMajorVersion}.${ideMinorVersion}")
  }
}