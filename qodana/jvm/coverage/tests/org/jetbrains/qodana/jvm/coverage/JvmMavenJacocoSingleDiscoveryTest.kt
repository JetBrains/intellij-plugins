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
class JvmMavenJacocoSingleDiscoveryTest(case: Case) {
  private val coverage by jvmCoverageDiscoveryFixture(case)

  @Test fun discoverCoverage(): Unit = coverage.runDiscovery()

  companion object {
    @JvmStatic
    fun data(): Collection<Case> = listOf(
      Case("jacocoSite", ReportLocation("report.xml", "target/site/jacoco/jacoco.xml")),
      Case("jacocoIt", ReportLocation("report.xml", "target/site/jacoco-it/jacoco.xml")),
      Case("jacocoAggregate", ReportLocation("report.xml", "target/site/jacoco-aggregate/jacoco.xml")),
    )
  }
}
