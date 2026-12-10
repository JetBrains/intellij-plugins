package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.license.QodanaLicense
import org.jetbrains.qodana.license.QodanaLicenseType
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.testFramework.QodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test


/**
 * Common tests of cleanup/apply fixes functionality.
 * Each subclass runs them with its own [FixesStrategy], and gets its own project.
 */
@TestApplication
abstract class QodanaQuickFixesCommonTests(strategy: FixesStrategy) {
  companion object {
    @JvmStatic
    protected val projectFixture = qodanaRunnerProjectFixture()
  }

  protected val quickFixes by qodanaQuickFixesFixture(projectFixture, strategy)

  protected val qodana: QodanaRunnerFixture get() = quickFixes.qodana

  @Test
  fun testConstantValue() {
    quickFixes.runTest("qodana.single:ConstantValue")
  }

  @Test
  fun testDoesntWorkForCommunity() {
    qodana.updateQodanaConfig {
      it.copy(
        license = QodanaLicense(QodanaLicenseType.COMMUNITY, false, null)
      )
    }
    quickFixes.runTest("qodana.single:ConstantValue")
  }

  @Test
  fun testFormattingProblems() {
    quickFixes.runTest("qodana.recommended")
  }

  @Test
  fun testTwoProblemsOnOneRegion() {
    quickFixes.runTest("qodana.recommended")
  }

  @Test
  fun testNestedProblems() {
    quickFixes.runTest("qodana.recommended")
  }

  @Test
  fun testInterferingProblems() {
    quickFixes.runTest("qodana.recommended")
  }

  @Test
  fun testProtectedMemberInFinalClassInspection() {
    quickFixes.runTest("qodana.single:ProtectedMemberInFinalClass")
  }
}
