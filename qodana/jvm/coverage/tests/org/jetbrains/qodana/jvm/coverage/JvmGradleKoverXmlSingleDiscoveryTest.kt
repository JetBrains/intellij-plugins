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
class JvmGradleKoverXmlSingleDiscoveryTest(case: Case) {
  private val coverage by jvmCoverageDiscoveryFixture(case)

  @Test fun discoverCoverage(): Unit = coverage.runDiscovery()

  companion object {
    @JvmStatic
    fun data(): Collection<Case> = listOf(
      Case("koverReport", ReportLocation("report.xml", "build/reports/kover/report.xml")),
      Case("koverXmlSubdir", ReportLocation("report.xml", "build/reports/kover/xml/report.xml")),
      Case("koverProjectXmlDir", ReportLocation("report.xml", "reports/kover/project-xml/report.xml")),
      Case("koverCoverageXmlName", ReportLocation("report.xml", "build/reports/kover/coverage.xml")),
      Case("koverMavenSite", ReportLocation("report.xml", "target/site/kover/report.xml")),
    )
  }
}
