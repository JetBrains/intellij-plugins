package org.jetbrains.qodana.staticAnalysis.sarif

import com.intellij.openapi.application.PathManager
import com.intellij.openapi.util.io.FileUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.qodana.sarif.SarifUtil
import com.jetbrains.qodana.sarif.baseline.BaselineCalculation.ENCLOSING_SCOPE_INDICATOR
import com.jetbrains.qodana.sarif.baseline.BaselineCalculation.EQUAL_INDICATOR
import com.jetbrains.qodana.sarif.baseline.BaselineCalculation.EXTRACTION_AND_REFACTOR_TOLERANT_INDICATOR
import com.jetbrains.qodana.sarif.baseline.BaselineCalculation.MOVE_AND_REFACTOR_TOLERANT_INDICATOR
import com.jetbrains.qodana.sarif.model.ArtifactLocation
import com.jetbrains.qodana.sarif.model.Location
import com.jetbrains.qodana.sarif.model.Message
import com.jetbrains.qodana.sarif.model.PhysicalLocation
import com.jetbrains.qodana.sarif.model.Result
import com.jetbrains.qodana.sarif.model.Run
import com.jetbrains.qodana.sarif.model.SarifReport
import com.jetbrains.qodana.sarif.model.VersionedMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.qodana.staticAnalysis.inspections.runner.ProblemType
import org.jetbrains.qodana.staticAnalysis.inspections.runner.QodanaToolResultDatabase
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.BaselineEqualityV1
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.StringWriter
import java.nio.file.Path
import kotlin.io.path.absolutePathString

@TestApplication
class DatabaseProblemsFlowTest {
  private val commonPathsInspectionsSample = listOf(
    Path.of("JSUnresolvedVariable.json"),
    Path.of("BusyWait.json"),
  )
  private lateinit var database: QodanaToolResultDatabase
  private val gson = SarifUtil.createGson()

  @TempDir
  lateinit var tempDir: Path

  @BeforeEach
  fun setUpDb() {
    database = QodanaToolResultDatabase.create(getTempOutputPath())
    commonPathsInspectionsSample.forEach { p ->
      val run = gson.fromJson(getTestDataPath().resolve(p).toFile().readText(), Run::class.java)
      run.results.forEach { r ->
        database.insert("", r.ruleId, BaselineEqualityV1.calculate(r), gson.toJson(r, Result::class.java))
      }
    }
  }

  @AfterEach
  fun closeDb() {
    database.close()
  }

  @Test
  fun `producing common results`(): Unit = runBlocking {
    val testDataPath = getTestDataPath()

    val testSarifPath = testDataPath.resolve("test-sarif.json")
    val report = SarifReport().withRuns(listOf(Run().withResults(database.resultsFlowByGroup("").toList())))
    val writer = StringWriter()
    SarifUtil.writeReport(writer, report)

    PlatformTestUtil.assertSameLinesWithFile(testSarifPath.absolutePathString(), writer.toString())
  }

  @Test
  fun `iterate twice on FileProblemsIterable`(): Unit = runBlocking {
    val testDataPath = getTestDataPath()
    val databaseProblemsFlow = database.resultsFlowByGroup("")

    val testSarifPath = testDataPath.resolve("test-sarif.json")
    val expectedResults = SarifUtil.readReport(testSarifPath)
      .runs.first().results.toMutableSet()
    val expectedResultsSecondRun = expectedResults.toMutableList()

    databaseProblemsFlow.collect { result ->
      assertTrue(result in expectedResults, couldNotFindResultMessage(result))
      expectedResults.remove(result)
    }
    assertThat(expectedResults).isEmpty()

    databaseProblemsFlow.collect { result ->
      assertTrue(result in expectedResultsSecondRun, couldNotFindResultMessage(result))
      expectedResultsSecondRun.remove(result)
    }
    assertThat(expectedResultsSecondRun).isEmpty()
  }

  @Test
  fun `iterate in parallel on FileProblemsIterable`(): Unit = runBlocking {
    val testDataPath = getTestDataPath()
    val databaseProblemsFlow = database.resultsFlowByGroup("")

    val testSarifPath = testDataPath.resolve("test-sarif.json")
    val expectedResults = SarifUtil.readReport(testSarifPath)
      .runs.first().results.toMutableSet()
    val expectedResultsSecondRun = expectedResults.toMutableList()

    launch(Dispatchers.IO) {
      databaseProblemsFlow.collect { result ->
        assertTrue(result in expectedResults, couldNotFindResultMessage(result))
        expectedResults.remove(result)
      }
      assertThat(expectedResults).isEmpty()
    }

    launch(Dispatchers.IO) {
      databaseProblemsFlow.collect { result ->
        assertTrue(result in expectedResultsSecondRun, couldNotFindResultMessage(result))
        expectedResultsSecondRun.remove(result)
      }
      assertThat(expectedResultsSecondRun).isEmpty()
    }
  }

  @Test
  fun `vulnerable dependencies with related problems use the related location type`(): Unit = timeoutRunBlocking {
    val location = Location().withPhysicalLocation(PhysicalLocation().withArtifactLocation(ArtifactLocation().withUri("src/Usage.kt")))
    val result = loadRelatedResult("VulnerableLibrariesLocal", listOf(location))

    assertEquals(ProblemType.VULNERABLE_API_WITH_RELATED_LOCATIONS.name, result.properties?.get(PROBLEM_TYPE)?.toString())
    assertEquals(listOf(location), result.relatedLocations.toList())
  }

  @Test
  fun `vulnerable dependencies without related problems keep the regular type`(): Unit = timeoutRunBlocking {
    val result = loadRelatedResult("VulnerableLibrariesLocal", emptyList())

    assertEquals(ProblemType.REGULAR.name, result.properties?.get(PROBLEM_TYPE)?.toString())
    assertThat(result.relatedLocations).isEmpty()
  }

  @Test
  fun `other inspections with related problems keep the regular type`(): Unit = timeoutRunBlocking {
    val location = Location().withPhysicalLocation(PhysicalLocation().withArtifactLocation(ArtifactLocation().withUri("src/Usage.kt")))
    val result = loadRelatedResult("VulnerableAPI", listOf(location))

    assertEquals(ProblemType.REGULAR.name, result.properties?.get(PROBLEM_TYPE)?.toString())
    assertEquals(listOf(location), result.relatedLocations.toList())
  }

  private suspend fun loadRelatedResult(ruleId: String, relatedLocations: List<Location>): Result {
    val rootHash = "dependency"
    val result = Result().withRuleId(ruleId).apply {
      getOrAssignProperties()[RELATED_PROBLEMS_ROOT_HASH_PROP] = rootHash
      getOrAssignProperties()[PROBLEM_TYPE] = ProblemType.REGULAR
    }
    database.insert("related", ruleId, rootHash, gson.toJson(result))
    if (relatedLocations.isNotEmpty()) {
      val relatedResult = Result().withRuleId("VulnerableAPI").withLocations(relatedLocations)
      database.insertRelatedProblem(rootHash, gson.toJson(relatedResult))
    }
    return database.resultsFlowByGroup("related").toList().single()
  }

  @Test
  fun `duplicate collapse prefers structural fingerprint metadata`(): Unit = runBlocking {
    val inspectionGroup = "fingerprint-richness"
    val inspectionId = "SplitModeApiUsage"
    val sharedDatabaseHash = "same-equal-indicator-v1"
    val descriptorAwareResult = duplicateResult(withStructuralMetadata = true)
    val exportedXmlResult = duplicateResult(withStructuralMetadata = false)

    database.insert(inspectionGroup, inspectionId, sharedDatabaseHash, gson.toJson(exportedXmlResult, Result::class.java))
    database.insert(inspectionGroup, inspectionId, sharedDatabaseHash, gson.toJson(descriptorAwareResult, Result::class.java))

    val results = database.resultsFlowByGroup(inspectionGroup).toList()

    assertEquals(1, results.size)
    val result = results.single()
    assertEquals("descriptor-aware-v2", result.partialFingerprints.get(EQUAL_INDICATOR, 2))
    assertEquals("move-and-refactor-tolerant", result.partialFingerprints.get(MOVE_AND_REFACTOR_TOLERANT_INDICATOR, 1))
    assertEquals("extraction-and-refactor-tolerant", result.partialFingerprints.get(EXTRACTION_AND_REFACTOR_TOLERANT_INDICATOR, 1))
    assertEquals("enclosing-scope", result.partialFingerprints.get(ENCLOSING_SCOPE_INDICATOR, 1))
  }


  private fun getTestDataPath(): Path {
    return Path.of(PathManager.getHomePath(), "contrib", "qodana", "core", "test-data", DatabaseProblemsFlowTest::class.java.simpleName)
  }

  private fun getTempOutputPath(): Path {
    return FileUtil.createTempDirectory(tempDir.toFile(), "db", null, true).toPath()
  }

  private fun couldNotFindResultMessage(result: Result) =
    "Couldn't find result with id ${result.ruleId}, equalIndicator: ${result.partialFingerprints.getLastValue(EQUAL_INDICATOR)}"

  private fun duplicateResult(withStructuralMetadata: Boolean): Result {
    val partialFingerprints = VersionedMap<String>().apply {
      put(EQUAL_INDICATOR, 1, "same-equal-indicator-v1")
      put(EQUAL_INDICATOR, 2, if (withStructuralMetadata) "descriptor-aware-v2" else "exported-xml-v2")
      if (withStructuralMetadata) {
        put(MOVE_AND_REFACTOR_TOLERANT_INDICATOR, 1, "move-and-refactor-tolerant")
        put(EXTRACTION_AND_REFACTOR_TOLERANT_INDICATOR, 1, "extraction-and-refactor-tolerant")
        put(ENCLOSING_SCOPE_INDICATOR, 1, "enclosing-scope")
      }
    }

    return Result().apply {
      ruleId = "SplitModeApiUsage"
      message = Message().withText("Structural duplicate")
      this.partialFingerprints = partialFingerprints
    }
  }
}
