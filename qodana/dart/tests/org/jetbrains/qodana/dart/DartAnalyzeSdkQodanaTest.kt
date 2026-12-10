package org.jetbrains.qodana.dart

import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.qodana.sarif.model.Level
import com.jetbrains.qodana.sarif.model.Notification
import com.jetbrains.qodana.sarif.model.Result
import com.jetbrains.qodana.sarif.SarifUtil
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

@TestApplication
internal class DartAnalyzeSdkQodanaTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val dart by dartAnalyzeQodanaFixture(
    projectFixture,
    testDataBasePath = { testClass, testName -> Path.of(testClass.simpleName, testDataDirectory(testName)) },
    projectSourcePath = {
      if (it.testName == "skips a project without Dart files") it.getTestDataPath("sources/test-module")
      else it.testData.resolve("dart-analyze/project")
    },
    createRunnerFactory = { _, _ -> createRunnerFactory() },
  )
  private val qodana get() = dart.qodana

  private fun testDataDirectory(testName: String): String = when (testName) {
    "skips a project without Dart files" -> "noDartFiles"
    "skips Dart files outside only directory" -> "outsideOnlyDirectory"
    "skips both disabled Dart inspections" -> "disabledInspections"
    else -> testName
  }

  private var executable: DartExecutable = DartExecutable.Missing
  private var runnerCreations = 0
  private var versionResult = DartAnalyzeProcessResult(0, "Dart SDK version: test", "")
  private val commands = mutableListOf<List<String>>()

  @BeforeEach
  fun setUp() {
    qodana.updateQodanaConfig { it.copy(disableSanityInspections = false) }
  }

  private fun createRunnerFactory(): DartAnalyzeRunnerFactory = DartAnalyzeRunnerFactory {
    runnerCreations++
    DartExecutableRunner(
      executableResolver = DartExecutableResolver { _, _ -> executable },
      processExecutor = object : DartAnalyzeProcessExecutor {
        override suspend fun execute(command: List<String>, workingDirectory: Path): DartAnalyzeProcessResult {
          commands.add(command)
          return when (command[1]) {
            "--version" -> versionResult
            "analyze" -> DartAnalyzeProcessResult(0, "{\"diagnostics\":[]}", "")
            else -> error("Unexpected Dart command: $command")
          }
        }
      },
    )
  }

  @Test
  fun `reports a missing SDK once when both inspections are enabled`() {
    qodana.runAnalysis()

    assertSdkFailureInSarif("QODANA_FLUTTER_PATH")
    assertEquals(2, runnerCreations)
    assertEquals(emptyList<List<String>>(), commands)
  }

  @Test
  fun `reports an unusable SDK as a sanity issue`() {
    executable = DartExecutable.Unusable("/missing/dart-sdk", DartExecutable.Reason.NOT_FOUND)

    qodana.runAnalysis()

    assertSdkFailureInSarif("/missing/dart-sdk")
  }

  @Test
  fun `reports an SDK failure for a file scope`() {
    qodana.updateQodanaConfig {
      it.copy(
        exclude = listOf(InspectScope("DartAnalyze")),
        include = listOf(InspectScope("DartAnalyze", paths = listOf("lib/main.dart"))),
      )
    }

    qodana.runAnalysis()

    assertSdkFailureInSarif("QODANA_FLUTTER_PATH")
  }

  @Test
  fun `skips a project without Dart files`() {
    qodana.runAnalysis()

    assertSkippedAnalysis()
  }

  @Test
  fun `skips Dart files outside only directory`() {
    val directory = Files.createDirectory(qodana.qodanaConfig.projectPath.resolve("config"))
    LocalFileSystem.getInstance().refreshAndFindFileByNioFile(directory)
    qodana.updateQodanaConfig { it.copy(onlyDirectory = Path.of("config")) }

    qodana.runAnalysis()

    assertSkippedAnalysis()
  }

  @Test
  fun `checks SDK when DartAnalyze is disabled`() {
    qodana.updateQodanaConfig { it.copy(exclude = listOf(InspectScope("DartAnalyze"))) }

    qodana.runAnalysis()

    assertSdkFailureInSarif("QODANA_FLUTTER_PATH")
    assertEquals(1, runnerCreations)
    assertEquals(emptyList<List<String>>(), commands)
  }

  @Test
  fun `drops SDK failures when sanity is disabled`() {
    qodana.updateQodanaConfig { it.copy(disableSanityInspections = true) }

    qodana.runAnalysis()

    qodana.assertEmptySarifResults()
    assertNull(qodana.manager.sarifRun.properties?.get("qodana.sanity.results"))
    assertEquals(1, runnerCreations)
    assertEquals(emptyList<List<String>>(), commands)
  }

  @Test
  fun `drops SDK failures when the sanity inspection is excluded`() {
    qodana.updateQodanaConfig { it.copy(exclude = listOf(InspectScope(DART_SANITY_INSPECTION_ID))) }

    qodana.runAnalysis()

    qodana.assertEmptySarifResults()
    assertNull(qodana.manager.sarifRun.properties?.get("qodana.sanity.results"))
    assertEquals(1, runnerCreations)
    assertEquals(emptyList<List<String>>(), commands)
  }

  @Test
  fun `skips both disabled Dart inspections`() {
    qodana.updateQodanaConfig {
      it.copy(exclude = listOf(InspectScope("DartAnalyze"), InspectScope(DART_SANITY_INSPECTION_ID)))
    }

    qodana.runAnalysis()

    assertSkippedAnalysis()
  }

  @Test
  fun `reports a failed SDK probe once and skips analysis`() {
    executable = DartExecutable.Available(Path.of("dart"))
    versionResult = DartAnalyzeProcessResult(1, "", "SDK failed")

    qodana.runAnalysis()

    assertSdkFailureInSarif("SDK failed")
    // once in normal inspection, once in sanity (done so sanity inspection checks something by itself)
    // two errors reported under sanity inspection, duplicated results are filtered
    assertEquals(listOf(listOf("dart", "--version"), listOf("dart", "--version")), commands)
  }

  @Test
  fun `runs analysis once after successful SDK probes`() {
    executable = DartExecutable.Available(Path.of("dart"))

    qodana.runAnalysis()

    qodana.assertEmptySarifResults()
    assertNull(qodana.manager.sarifRun.properties?.get("qodana.sanity.results"))
    assertEquals(2, commands.count { it == listOf("dart", "--version") })
    assertEquals(1, commands.count { it == listOf("dart", "analyze", "--format=json", ".") })
  }

  @Test
  fun `reports an SDK failure when only directory contains Dart files`() {
    qodana.updateQodanaConfig { it.copy(onlyDirectory = Path.of("lib")) }

    qodana.runAnalysis()

    assertSdkFailureInSarif("QODANA_FLUTTER_PATH")
    assertEquals(2, runnerCreations)
  }

  private fun assertSkippedAnalysis() {
    qodana.assertSarifResults()
    assertEquals(0, runnerCreations)
    assertEquals(emptyList<Notification>(), qodana.manager.sarifRun.invocations.single().toolExecutionNotifications.orEmpty())
  }

  // framework filters out duplicates before comparing thus using dedicated checks here
  private fun assertSdkFailureInSarif(messageFragment: String) {
    assertEquals(emptyList<Result>(), qodana.manager.sarifRun.results)
    val sanityResults = SarifUtil.readResultsFromObject(requireNotNull(qodana.manager.sarifRun.properties?.get("qodana.sanity.results")))
    assertEquals(1, sanityResults.size)
    val result = sanityResults.single()
    assertEquals(DART_SANITY_INSPECTION_ID, result.ruleId)
    assertEquals(Level.ERROR, result.level)
    assertEquals($$"file://$PROJECT_DIR$", result.singleLocation().physicalLocation.artifactLocation.uri)
    assertTrue(result.message.text.contains(messageFragment))
    assertEquals(emptyList<Notification>(), qodana.manager.sarifRun.invocations.single().toolExecutionNotifications.orEmpty())
  }
}
