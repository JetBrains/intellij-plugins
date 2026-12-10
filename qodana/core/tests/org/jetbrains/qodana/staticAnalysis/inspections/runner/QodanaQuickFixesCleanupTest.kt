package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerFixture.Companion.assertSameLines
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.readText

@TestApplication
class QodanaQuickFixesCleanupTest : QodanaQuickFixesCommonTests(FixesStrategy.CLEANUP) {
  @Test
  fun testPointlessArithmeticCleanupIsStableAcrossRuns() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:PointlessArithmeticExpression"),
        disableSanityInspections = true,
        runPromoInspections = false,
      )
    }

    val sourceFile = Path.of(qodana.project.basePath!!, "test-module", "App.java")
    val expectedAfterCleanup = qodana.getTestDataPath("afterFixes/App.java").readText()

    qodana.runAnalysis()

    val textAfterFirstRun = sourceFile.readText()
    assertSameLines(expectedAfterCleanup, textAfterFirstRun)

    qodana.runAnalysis()

    assertSameLines(textAfterFirstRun, sourceFile.readText())
  }
}
