package org.jetbrains.qodana.jvm.kotlin

import com.intellij.openapi.application.PluginPathManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.inspections.runner.qodanaQuickFixesFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/KotlinQuickFixesApplyTest")
@TestApplication
class KotlinQuickFixesApplyTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val quickFixes by qodanaQuickFixesFixture(
    projectFixture,
    FixesStrategy.APPLY,
    testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "jvm", "kotlin", "test-data"),
  )

  @Test
  fun testConstantConditionInNestedIf() {
    quickFixes.runTest("qodana.single:KotlinConstantConditions")
  }
}
