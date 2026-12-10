package org.jetbrains.qodana.dart

import com.intellij.openapi.application.writeAction
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.common.timeoutRunBlocking
import com.jetbrains.qodana.sarif.SarifUtil
import com.jetbrains.qodana.sarif.baseline.BaselineCalculation
import com.jetbrains.qodana.sarif.model.Result
import com.jetbrains.qodana.sarif.model.SarifReport
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaBaseline
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText

@TestApplication
internal class DartAnalyzeBaselineTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val analyzeResponses: MutableMap<String, RecordedDartAnalyzeResponse> = mutableMapOf(
    "" to readDartAnalyzeTestData("fingerprints.json"),
  )

  private val dart by dartAnalyzeQodanaFixture(projectFixture, analyzeResponses = { analyzeResponses })
  private val qodana get() = dart.qodana

  @Test
  fun `keeps fingerprints stable on retrigger and separates diagnostics at the same location`() {
    qodana.runAnalysis()
    assertEquals(2, qodana.manager.sarifRun.results.size)
    qodana.assertSarifResults()

    qodana.runAnalysis()
    assertEquals(2, qodana.manager.sarifRun.results.size)
    qodana.assertSarifResults()
  }

  @Test
  fun `matches reported Dart diagnostics against a saved baseline`() {
    qodana.runAnalysis()
    val initialFingerprints = resultsByRuleId().mapValues { fingerprints(it.value) }
    val baseline = qodana.outputBasePath.resolve("dart-baseline.sarif.json")
    Files.newBufferedWriter(baseline).use { writer ->
      SarifUtil.writeReport(writer, SarifReport().withRuns(listOf(qodana.manager.sarifRun)))
    }
    qodana.updateQodanaConfig { it.copy(baseline = QodanaBaseline.Local(baseline), includeAbsent = true) }

    qodana.runAnalysis()

    val results = resultsByRuleId()
    assertTrue(results.values.all { it.baselineState == Result.BaselineState.UNCHANGED })
    assertEquals(initialFingerprints, results.mapValues { fingerprints(it.value) })
  }

  @Test
  fun `baseline keeps definitions for remaining and absent diagnostic rules`() {
    updateSource(qodana.getTestDataPath("baseline-before.dart").readText())
    analyzeResponses[""] = readDartAnalyzeTestData("baseline-before.json")
    qodana.runAnalysis()

    val ruleId = "dart_unused_local_variable"
    val initialResults = qodana.manager.sarifRun.results.filter { it.ruleId == ruleId }
    assertEquals(2, initialResults.size)
    val firstFingerprint = fingerprints(initialResults.single { it.singleLocation().physicalLocation.region.startLine == 2 })
    val baseline = qodana.outputBasePath.resolve("dart-baseline.sarif.json")
    Files.newBufferedWriter(baseline).use { writer ->
      SarifUtil.writeReport(writer, SarifReport().withRuns(listOf(qodana.manager.sarifRun)))
    }
    qodana.updateQodanaConfig { it.copy(baseline = QodanaBaseline.Local(baseline), includeAbsent = true) }

    updateSource(qodana.getTestDataPath("baseline-after.dart").readText())
    analyzeResponses[""] = readDartAnalyzeTestData("baseline-after.json")
    qodana.runAnalysis()

    val results = qodana.manager.sarifRun.results.filter { it.ruleId == ruleId }
    assertEquals(2, results.size)
    val remaining = results.single { it.baselineState == Result.BaselineState.UNCHANGED }
    assertEquals(2, remaining.singleLocation().physicalLocation.region.startLine)
    assertNotEquals(firstFingerprint, fingerprints(remaining))
    val removed = results.single { it.baselineState == Result.BaselineState.ABSENT }
    assertEquals(3, removed.singleLocation().physicalLocation.region.startLine)

    val absentRuleId = "dart_undefined_identifier"
    assertEquals(3, qodana.manager.sarifRun.results.size)
    val absent = qodana.manager.sarifRun.results.single { it.ruleId == absentRuleId }
    assertEquals(Result.BaselineState.ABSENT, absent.baselineState)
    assertEquals(4, absent.singleLocation().physicalLocation.region.startLine)

    val components = listOf(qodana.manager.sarifRun.tool.driver) + qodana.manager.sarifRun.tool.extensions
    val component = components.single { component -> component.rules.any { it.id == "DartAnalyze" } }
    for (id in listOf(ruleId, absentRuleId)) {
      assertEquals(1, components.sumOf { component -> component.rules.count { it.id == id } })
      assertEquals("DartAnalyze", component.rules.single { it.id == id }.properties?.get("parentRuleId"))
    }
  }

  private fun updateSource(text: String): Unit = timeoutRunBlocking {
    val file = requireNotNull(VfsUtil.findFile(Path.of(qodana.project.basePath!!, "lib/main.dart"), false))
    writeAction { VfsUtil.saveText(file, text) }
  }

  private fun resultsByRuleId(): Map<String, Result> {
    val sarifResults = qodana.manager.sarifRun.results
    assertEquals(2, sarifResults.size, "Expected exactly one SARIF result per inspection")
    val results = sarifResults.associateBy { it.ruleId }
    assertEquals(
      setOf("dart_unused_local_variable", "dart_non_constant_identifier_names"),
      results.keys,
    )
    return results
  }

  private fun fingerprints(result: Result): Pair<String, String> {
    val partialFingerprints = requireNotNull(result.partialFingerprints)
    return requireNotNull(partialFingerprints.get(BaselineCalculation.EQUAL_INDICATOR, 1)) to
           requireNotNull(partialFingerprints.get(BaselineCalculation.EQUAL_INDICATOR, 2))
  }
}
