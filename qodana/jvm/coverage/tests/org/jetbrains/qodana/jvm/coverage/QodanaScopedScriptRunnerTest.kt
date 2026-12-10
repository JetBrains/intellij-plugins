package org.jetbrains.qodana.jvm.coverage

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaScriptConfig
import org.jetbrains.qodana.staticAnalysis.inspections.coverageData.COVERAGE_DATA
import org.jetbrains.qodana.staticAnalysis.script.scoped.SCOPED_SCRIPT_NAME
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Paths
import kotlin.io.path.writeText

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaScopedScriptRunnerTest")
@TestApplication
class QodanaScopedScriptRunnerTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "coverage", "test-data"))

  @BeforeEach
  fun setUp() {
    System.setProperty(COVERAGE_DATA, qodana.getTestDataPath("coverage").toString())
  }

  @AfterEach
  fun tearDown() {
    System.clearProperty(COVERAGE_DATA)
  }

  @Test
  fun testWithoutChangesData() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(SCOPED_SCRIPT_NAME, mapOf("scope-file" to scope.toString())),
        profile = QodanaProfileConfig.named("qodana.single:JvmCoverageInspection"),
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty("qodana.skip.coverage.issues.reporting", "true")
      qodana.runAnalysis()
    }
    finally {
      System.clearProperty("qodana.skip.coverage.issues.reporting")
    }
    qodana.assertSarifResults()
  }

  @Test
  fun testXmlReport() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(SCOPED_SCRIPT_NAME, mapOf("scope-file" to scope.toString())),
        profile = QodanaProfileConfig.named("qodana.single:JvmCoverageInspection"),
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ {
            "firstLine" : 5,
            "count" : 1
          }, 
          {
             "firstLine" : 11,
             "count" : 4
          }],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty("qodana.skip.coverage.issues.reporting", "true")
      qodana.runAnalysis()
    }
    finally {
      System.clearProperty("qodana.skip.coverage.issues.reporting")
    }
    qodana.assertSarifResults()
  }

  @Test
  fun testFirstStepComputesNothing() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")

    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(SCOPED_SCRIPT_NAME, mapOf("scope-file" to scope.toString())),
        profile = QodanaProfileConfig.named("qodana.single:JvmCoverageInspection"),
      )
    }

    scope.writeText("""
      {
        "files" : [ {
          "path" : "test-module/A.java",
          "added" : [ {
            "firstLine" : 5,
            "count" : 1
          }, 
          {
             "firstLine" : 11,
             "count" : 4
          }],
          "deleted" : [ ]
        } ]
      }
    """.trimIndent())

    try {
      System.setProperty("qodana.skip.coverage.computation", "true")
      qodana.runAnalysis()
    }
    finally {
      System.clearProperty("qodana.skip.coverage.computation")
    }
    qodana.assertSarifResults()
  }
}