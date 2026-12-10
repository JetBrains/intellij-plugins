package org.jetbrains.qodana.inspectionKts.js

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.qodana.sarif.model.Result
import com.jetbrains.qodana.sarif.model.Run
import org.jetbrains.qodana.inspectionKts.core.FORCE_DISABLE_INSPECTION_KTS
import org.jetbrains.qodana.inspectionKts.templates.InspectionKtsTemplate
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.reinstantiateInspectionRelatedServices
import org.jetbrains.qodana.staticAnalysis.withSystemProperty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText

// The contract with Qodana CLI, spelled out to pin the names.
private const val INTERNAL_INSPECTIONS_KTS_DIR_PROPERTY = "qodana.internal.inspections.kts.dir"
private const val INTERNAL_INSPECTIONS_RESULTS_KEY = "qodana.internal.results"
private const val INTERNAL_INSPECTIONS_ID_PREFIX = "qodana.internal."

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaJsInspectionKtsTest")
@TestApplication
class QodanaJsInspectionKtsTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "inspectionKts", "js", "test-data"))

  @Test
  fun `testTemplate provides valid inspection`(): Unit = QodanaTestFixture.runTest {
    val inspectionKtsTemplate = InspectionKtsTemplate.Provider.templates().first { it.uiDescriptor.id == JsInspectionKtsTemplateProvider.ID }
    val filename = "my-js-inspection"
    val inspectionKtsContent = inspectionKtsTemplate.templateContent.invoke(filename)

    withInspectionKtsFile(qodana.qodanaConfig.projectPath, filename, inspectionKtsContent) {
      qodana.updateQodanaConfig {
        it.copy(
          profile = QodanaProfileConfig.named("qodana.single:MyJsInspection"),
        )
      }
      reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
      reinstantiateKtsServices(qodana.project, qodana.testRootDisposable)

      qodana.runAnalysis()

      qodana.assertSarifResults()
    }
  }

  @Test
  fun `testInspection works in flexinspect subdir`(): Unit = QodanaTestFixture.runTest {
    val inspectionKtsTemplate = InspectionKtsTemplate.Provider.templates().first { it.uiDescriptor.id == JsInspectionKtsTemplateProvider.ID }
    val filename = "my-js-inspection"
    val inspectionKtsContent = inspectionKtsTemplate.templateContent.invoke(filename)

    withInspectionKtsFile(qodana.qodanaConfig.projectPath, "js/$filename", inspectionKtsContent) {
      qodana.updateQodanaConfig {
        it.copy(
          profile = QodanaProfileConfig.named("qodana.single:MyJsInspection"),
        )
      }
      reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
      reinstantiateKtsServices(qodana.project, qodana.testRootDisposable)

      qodana.runAnalysis()

      qodana.assertSarifResults()
    }
  }

  @Test
  fun `testInternal inspection results stay out of report`(): Unit = QodanaTestFixture.runTest {
    val inspectionKtsTemplate = InspectionKtsTemplate.Provider.templates().first { it.uiDescriptor.id == JsInspectionKtsTemplateProvider.ID }
    val filename = "my-js-inspection"

    withInternalInspectionKtsFile(filename, inspectionKtsTemplate.templateContent.invoke(filename)) {
      qodana.updateQodanaConfig {
        it.copy(
          profile = QodanaProfileConfig.named("empty"),
        )
      }
      reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
      reinstantiateKtsServices(qodana.project, qodana.testRootDisposable)

      qodana.runAnalysis()
    }

    assertEquals(emptyList<Result>(), qodana.manager.sarifRun.results.orEmpty())
    assertOnlyInternalResults(qodana.manager.sarifRun)
  }

  @Test
  fun `testInternal inspection stays internal in recommended profile`(): Unit = QodanaTestFixture.runTest {
    val inspectionKtsTemplate = InspectionKtsTemplate.Provider.templates().first { it.uiDescriptor.id == JsInspectionKtsTemplateProvider.ID }
    val filename = "my-js-inspection"

    withInternalInspectionKtsFile(filename, inspectionKtsTemplate.templateContent.invoke(filename)) {
      qodana.updateQodanaConfig {
        it.copy(
          profile = QodanaProfileConfig.named("qodana.recommended"),
        )
      }
      reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
      reinstantiateKtsServices(qodana.project, qodana.testRootDisposable)

      qodana.runAnalysis()
    }

    // `qodana.recommended` enables FlexInspect inspections, the internal one included, but Qodana runs it in the internal group only.
    assertOnlyInternalResults(qodana.manager.sarifRun)
  }

  @Test
  fun `testInternal inspection does not clash with project one of same id`(): Unit = QodanaTestFixture.runTest {
    val inspectionKtsTemplate = InspectionKtsTemplate.Provider.templates().first { it.uiDescriptor.id == JsInspectionKtsTemplateProvider.ID }
    val filename = "my-js-inspection"
    val inspectionKtsContent = inspectionKtsTemplate.templateContent.invoke(filename)

    withInspectionKtsFile(qodana.qodanaConfig.projectPath, filename, inspectionKtsContent) {
      withInternalInspectionKtsFile(filename, inspectionKtsContent) {
        qodana.updateQodanaConfig {
          it.copy(
            profile = QodanaProfileConfig.named("qodana.single:MyJsInspection"),
          )
        }
        reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
        reinstantiateKtsServices(qodana.project, qodana.testRootDisposable)

        qodana.runAnalysis()
      }
    }

    val run = qodana.manager.sarifRun
    assertEquals(List(3) { "MyJsInspection" }, run.results.orEmpty().map { it.ruleId })
    assertOnlyInternalResults(run)
  }

  @Test
  fun `testInternal inspection compilation failure does not break analysis`(): Unit = QodanaTestFixture.runTest {
    withInternalInspectionKtsFile("broken", "this is not kotlin") {
      qodana.updateQodanaConfig {
        it.copy(
          profile = QodanaProfileConfig.named("empty"),
        )
      }
      reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
      reinstantiateKtsServices(qodana.project, qodana.testRootDisposable)

      qodana.runAnalysis()
    }

    qodana.assertSarifExitCode(0)
    assertNull(qodana.manager.sarifRun.properties?.get(INTERNAL_INSPECTIONS_RESULTS_KEY))
  }

  @Test
  fun `testDisabled flexInspect doesnt hang`(): Unit = QodanaTestFixture.runTest {
    withSystemProperty(FORCE_DISABLE_INSPECTION_KTS, "true") {
      qodana.updateQodanaConfig {
        it.copy(
          profile = QodanaProfileConfig.named("empty"),
        )
      }
      qodana.runAnalysis()
    }
  }
}

private fun assertOnlyInternalResults(run: Run) {
  val internalId = INTERNAL_INSPECTIONS_ID_PREFIX + "MyJsInspection"
  assertFalse(run.results.orEmpty().any { it.ruleId == internalId })
  val rules = (listOfNotNull(run.tool.driver) + run.tool.extensions.orEmpty()).flatMap { it.rules.orEmpty() }
  assertFalse(rules.any { it.id == internalId })
  val internalResults = run.properties?.get(INTERNAL_INSPECTIONS_RESULTS_KEY) as? List<*>
  // The same three problems in App.js that `testInspection works in flexinspect subdir` reports.
  assertEquals(List(3) { internalId }, internalResults.orEmpty().map { (it as Result).ruleId })
}

@OptIn(ExperimentalPathApi::class)
private suspend fun withInternalInspectionKtsFile(filename: String, content: String, action: suspend () -> Unit) {
  val directory = createTempDirectory("internal-inspections")
  try {
    directory.resolve("$filename.inspection.kts").writeText(content)
    withSystemProperty(INTERNAL_INSPECTIONS_KTS_DIR_PROPERTY, directory.toString()) {
      action()
    }
  }
  finally {
    directory.deleteRecursively()
  }
}
