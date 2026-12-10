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
class JsLcovSingleDiscoveryTest(case: Case) {
  private val coverage by qodanaCoverageDiscoveryFixture("JsCoverageInspection", case)

  @Test
  fun discoverCoverage(): Unit = coverage.runDiscovery()

  companion object {
    @JvmStatic
    fun data(): Collection<Case> = listOf(
      Case("coverageDir", ReportLocation("report.info", "coverage/lcov.info")),
      Case("projectRoot", ReportLocation("report.info", "lcov.info")),
      Case("coverageInfoName", ReportLocation("report.info", "coverage.info")),
      Case("nestedCoverageDir", ReportLocation("report.info", "module/coverage/lcov.info")),
      Case("packagesCoverageDir", ReportLocation("report.info", "packages/pkg/coverage/lcov.info")),
      Case("appsCoverageDir", ReportLocation("report.info", "apps/web/coverage/lcov.info")),
      Case("testCoverageDir", ReportLocation("report.info", "test-coverage/lcov.info")),
      Case("reportsDir", ReportLocation("report.info", "reports/lcov.info")),
      Case("genericInfoName", ReportLocation("report.info", "coverage/results.info")),
      Case("bazelDat", ReportLocation("report.info", "bazel-out/_coverage/coverage.dat")),
    )
  }
}
