package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.nio.file.Path

@TestDataPath($$"$CONTENT_ROOT/core/test-data/QodanaRunnerTest")
@TestApplication
class QodanaRunnerVersionControlProvenanceTest {
  private val projectFixture = qodanaRunnerProjectFixture()

  private val vcs by qodanaRunnerWithVcsFixture(
    projectFixture,
    testDataBasePath = { _, _ -> Path.of("QodanaRunnerTest", "empty profile") },
    makeInitialCommit = false,
  )
  private val qodana get() = vcs.qodana

  @Test
  fun `test no HEAD produces degraded version control provenance`(): Unit = runBlocking {
    qodana.runAnalysis()

    qodana.assertSarifResults()
    val versionControlDetails = qodana.manager.sarifRun.versionControlProvenance.single()
    Assertions.assertNull(versionControlDetails.repositoryUri)
    Assertions.assertNull(versionControlDetails.revisionId)
    Assertions.assertEquals("master", versionControlDetails.branch)
    Assertions.assertNull(versionControlDetails.revisionTag)
    Assertions.assertNull(versionControlDetails.asOfTimeUtc)
    Assertions.assertNull(versionControlDetails.mappedTo)
    Assertions.assertEquals(mapOf("vcsType" to "Git", "repoUrl" to ""), versionControlDetails.properties)
  }
}
