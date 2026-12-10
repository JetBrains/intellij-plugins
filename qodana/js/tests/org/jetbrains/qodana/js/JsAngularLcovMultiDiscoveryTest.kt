package org.jetbrains.qodana.js

import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture.Case
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture.ReportLocation
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageDiscoveryFixture
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource

@TestApplication
@ParameterizedClass(name = "{0}")
@MethodSource("data")
class JsAngularLcovMultiDiscoveryTest(case: Case) {
  private val coverage by qodanaCoverageDiscoveryFixture("JsCoverageInspection", case)

  @Test
  fun discoverCoverage(): Unit = coverage.runDiscovery()

  companion object {
    @JvmStatic
    fun data(): Collection<Case> = listOf(
      Case(
        "multiProject",
        ReportLocation("report-app.info", "coverage/app/lcov.info"),
        ReportLocation("report-lib.info", "coverage/lib/lcov.info"),
      ),
    )
  }
}
