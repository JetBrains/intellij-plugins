package org.jetbrains.qodana.jvm.coverage

import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture.Case
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture.ReportLocation
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource

@TestApplication
@ParameterizedClass(name = "{0}")
@MethodSource("data")
class AndroidAgpCoverageSingleDiscoveryTest(case: Case) {
  private val coverage by jvmCoverageDiscoveryFixture(case)

  @Test fun discoverCoverage(): Unit = coverage.runDiscovery()

  companion object {
    @JvmStatic
    fun data(): Collection<Case> = listOf(
      Case("unitDebug", ReportLocation("report.xml", "build/reports/coverage/test/debug/report.xml")),
      Case("androidDebug", ReportLocation("report.xml", "build/reports/coverage/androidTest/debug/report.xml")),
      Case("unitFlavorDebug", ReportLocation("report.xml", "build/reports/coverage/test/foss/debug/report.xml")),
      Case("androidFlavorConnected", ReportLocation("report.xml", "build/reports/coverage/androidTest/playstore/debug/report.xml")),
    )
  }
}
