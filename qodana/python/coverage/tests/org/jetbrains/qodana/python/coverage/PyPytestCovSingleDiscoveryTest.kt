package org.jetbrains.qodana.python.coverage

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
class PyPytestCovSingleDiscoveryTest(case: Case) {
  private val coverage by qodanaCoverageDiscoveryFixture("PyCoverageInspection", case)

  @Test
  fun discoverCoverage(): Unit = coverage.runDiscovery()

  companion object {
    @JvmStatic
    fun data(): Collection<Case> = listOf(
      Case("coverageXmlRoot", ReportLocation("report.xml", "coverage.xml")),
      Case("pytestCoverageName", ReportLocation("report.xml", "pytest-coverage.xml")),
      Case("coverageDir", ReportLocation("report.xml", "coverage/coverage.xml")),
      Case("reportsDir", ReportLocation("report.xml", "reports/cov.xml")),
      Case("coverageReportsDir", ReportLocation("report.xml", "coverage-reports/coverage.xml")),
      Case("dotCoverageReportsDir", ReportLocation("report.xml", ".coverage-reports/coverage.xml")),
      Case("buildDir", ReportLocation("report.xml", "build/arbitary.xml")),
      Case("testResultsDir", ReportLocation("report.xml", "test-results/coverage.xml")),
      Case("targetDir", ReportLocation("report.xml", "target/coverage.xml")),
      Case("artifactsDir", ReportLocation("report.xml", "artifacts/coverage.xml")),
      Case("appsDir", ReportLocation("report.xml", "apps/svc/coverage.xml")),
      Case("packagesDir", ReportLocation("report.xml", "packages/pkg/coverage.xml")),
    )
  }
}
