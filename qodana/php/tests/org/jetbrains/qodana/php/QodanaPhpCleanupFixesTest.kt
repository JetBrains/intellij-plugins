package org.jetbrains.qodana.php

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.qodana.sarif.model.Result
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaPhpConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.absolutePathString
import kotlin.io.path.readText

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaPhpCleanupFixesTest")
@TestApplication
class QodanaPhpCleanupFixesTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "php", "test-data"))

  @Test
  fun testFullyQualifiedNamesCleanupIsStableAcrossRuns() {
    runCleanupTwiceAndAssertSingleRunCleanup()
  }

  @Test
  fun testFullyQualifiedNamesCleanupAcrossNamespaces() {
    runCleanupTwiceAndAssertSingleRunCleanup()
  }

  private fun runCleanupTwiceAndAssertSingleRunCleanup() {
    qodana.updateQodanaConfig {
      it.copy(
        fixesStrategy = FixesStrategy.CLEANUP,
        profile = QodanaProfileConfig.fromPath(qodana.getTestDataPath("inspection-profile.xml").absolutePathString()),
        php = QodanaPhpConfig("8.0"),
        disableSanityInspections = true,
        runPromoInspections = false,
      )
    }
    qodana.runBeforeAnalysis { config, project ->
      QodanaUpdatePhpLanguageLevel().configureForQodana(config, project)
    }

    val containerFile = Path.of(qodana.project.basePath!!, "test-module", "container.php")
    val expectedAfterCleanup = qodana.getTestDataPath("afterFixes/container.php").readText()

    qodana.runAnalysis()

    val textAfterFirstRun = containerFile.readText()
    QodanaRunnerFixture.assertSameLines(expectedAfterCleanup, textAfterFirstRun)

    qodana.runAnalysis()

    assertEquals(emptyList<Result>(), qodana.manager.sarifRun.results)
    qodana.assertSarifResults()
    QodanaRunnerFixture.assertSameLines(textAfterFirstRun, containerFile.readText())
  }
}
