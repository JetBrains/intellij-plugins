package org.jetbrains.qodana.jvm.java

import com.intellij.openapi.application.ApplicationInfo
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.projectRoots.JavaSdk
import com.intellij.openapi.projectRoots.ProjectJdkTable
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.testFramework.IdeaTestUtil
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.assertj.core.api.Assertions.assertThat
import org.intellij.lang.annotations.Language
import org.jetbrains.qodana.qodanaPluginLightFixture
import org.jetbrains.qodana.runDispatchingOnUi
import org.jetbrains.qodana.settings.QodanaConfigChangeService
import org.junit.jupiter.api.Test

@TestApplication
class QodanaConfigChangeServiceTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val qodanaFixture by qodanaPluginLightFixture(projectFixture)

  private val configChangeService get() = QodanaConfigChangeService.getInstance(qodanaFixture.project)

  @Test
  fun `test default generated qodana yaml with jdk`(): Unit = runDispatchingOnUi {
    withJavaJdk("17") {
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
        
        projectJDK: "17" #(Applied in CI/CD pipeline)
        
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

  private suspend fun withJavaJdk(version: String?, action: suspend () -> Unit) {
    val projectJDKTable = ProjectJdkTable.getInstance()
    val projectRootManager = ProjectRootManager.getInstance(qodanaFixture.project)
    val newJdk = JavaSdk.getInstance().createJdk("mock-jdk", IdeaTestUtil.requireRealJdkHome(), false).apply {
      val sdkModificator = sdkModificator
      sdkModificator.versionString = version
      ApplicationManager.getApplication().runWriteAction {
        sdkModificator.commitChanges()
      }
    }
    try {
      edtWriteAction {
        projectJDKTable.addJdk(newJdk, qodanaFixture.testRootDisposable)
        projectRootManager.projectSdk = newJdk
      }
      action.invoke()
    }
    finally {
      edtWriteAction {
        projectJDKTable.removeJdk(newJdk)
      }
    }
  }

  private fun String.updateVersion(): String {
    val ideMajorVersion = ApplicationInfo.getInstance().majorVersion
    val ideMinorVersion = ApplicationInfo.getInstance().minorVersionMainPart
    return this.replace("LINTER_PLACEHOLDER","${ideMajorVersion}.${ideMinorVersion}")
  }
}