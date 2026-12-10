package org.jetbrains.qodana.php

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
class PhpPhpunitCloverSingleDiscoveryTest(case: Case) {
  private val coverage by qodanaCoverageDiscoveryFixture("PhpCoverageInspection", case)

  @Test fun discoverCoverage(): Unit = coverage.runDiscovery()

  companion object {
    @JvmStatic
    fun data(): Collection<Case> = listOf(
      Case("cloverBuildLogs", ReportLocation("report.xml", "build/logs/clover.xml")),
      Case("cloverRoot", ReportLocation("report.xml", "clover.xml")),
      Case("phpunitCoverageRoot", ReportLocation("report.xml", "phpunit.coverage.xml")),
      Case("coverageDir", ReportLocation("report.xml", "coverage/coverage.xml")),
      Case("buildCoverageDir", ReportLocation("report.xml", "build/coverage/clover.xml")),
      Case("buildReportsDir", ReportLocation("report.xml", "build/reports/clover.xml")),
      Case("reportsDir", ReportLocation("report.xml", "reports/clover.xml")),
      Case("testReportsDir", ReportLocation("report.xml", "test-reports/clover.xml")),
      Case("testsCoverageDir", ReportLocation("report.xml", "tests/coverage/clover.xml")),
      Case("targetDir", ReportLocation("report.xml", "target/clover.xml")),
    )
  }
}
