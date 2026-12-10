package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.application.options.CodeStyle
import com.intellij.formatting.service.AsyncDocumentFormattingService
import com.intellij.lang.java.JavaLanguage
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.io.toCanonicalPath
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.readText
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import org.jetbrains.annotations.TestOnly
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.junit.jupiter.api.Assertions.assertNull
import java.nio.file.Path

/**
 * Creates a [QodanaQuickFixesFixture] that applies the fixes with [strategy].
 * [projectFixture] must come from [org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture].
 * [testData] is the test data directory, as in [qodanaRunnerFixture].
 *
 * The fixture sets the Java indent size of the project code style to 2 for the test.
 */
@TestOnly
fun qodanaQuickFixesFixture(
  projectFixture: TestFixture<Project>,
  strategy: FixesStrategy,
  testData: Path = QodanaRunnerFixture.DEFAULT_TEST_DATA,
): TestFixture<QodanaQuickFixesFixture> = testFixture("qodanaQuickFixesFixture") {
  val qodana = qodanaRunnerFixture(projectFixture, testData).init()
  qodana.updateQodanaConfig {
    it.copy(
      fixesStrategy = strategy
    )
  }
  val settings = CodeStyle.getSettings(qodana.project)
  val oldIndent = settings.getCommonSettings(JavaLanguage.INSTANCE).indentOptions?.INDENT_SIZE
  settings.getCommonSettings(JavaLanguage.INSTANCE).indentOptions?.INDENT_SIZE = 2
  initialized(QodanaQuickFixesFixture(qodana)) {
    CodeStyle.getSettings(qodana.project).getCommonSettings(JavaLanguage.INSTANCE).indentOptions?.INDENT_SIZE = oldIndent!!
  }
}

/**
 * Runs Qodana with fixes, and checks the SARIF results and the fixed files. Create it with [qodanaQuickFixesFixture].
 */
@TestOnly
class QodanaQuickFixesFixture internal constructor(
  /**
   * The runner of the test.
   */
  val qodana: QodanaRunnerFixture,
) {
  /**
   * Runs the analysis with the profile [profileName], and checks the results and the fixed files.
   */
  fun runTest(profileName: String) {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named(profileName)
      )
    }
    analyzeAndValidateResults()
  }

  /**
   * Runs the analysis with the profile file [profilePath], and checks the results and the fixed files.
   */
  fun runTestWithProfilePath(profilePath: String) {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.fromPath(profilePath),
      )
    }
    analyzeAndValidateResults()
  }

  private fun analyzeAndValidateResults() {
    qodana.runAnalysis()
    qodana.assertSarifResults()
    assertFixes()
  }

  private fun assertFixes() {
    val run = qodana.manager.sarifRun
    val afterFixesPath = qodana.getTestDataPath("afterFixes")

    val projectDir = VfsUtil.findFile(qodana.qodanaConfig.projectPath, false)
    val uris = run.results.map { result -> result.locations[0].physicalLocation.artifactLocation.uri }.distinct()
    uris.forEach { uri ->
      val file = VfsUtil.findRelativeFile(uri, projectDir)!!
      PlatformTestUtil.assertSameLinesWithFile(afterFixesPath.resolve(file.name).toCanonicalPath(), file.readText())
      val document = FileDocumentManager.getInstance().getCachedDocument(file)
      assertNull(document?.getUserData(AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY),
                 "FORMAT_DOCUMENT_SYNCHRONOUSLY leaked on ${file.name}")
    }
  }
}
