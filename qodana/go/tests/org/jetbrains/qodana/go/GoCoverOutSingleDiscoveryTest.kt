package org.jetbrains.qodana.go

import com.goide.sdk.GoSdk
import com.goide.sdk.GoSdkService
import com.goide.sdk.GoSdkVersion
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture.Case
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture.ReportLocation
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageDiscoveryFixture
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource
import java.nio.file.Path
import javax.swing.Icon

@TestApplication
@ParameterizedClass(name = "{0}")
@MethodSource("data")
class GoCoverOutSingleDiscoveryTest(case: Case) {
  // The cover profile keys files by the `go.mod` module path; the stubbed SDK resolves these GOPATH-style as
  // `srcDir/<import-path>`, so the project must live at `<root>/example.com/cover-single` with `srcDir = <root>`.
  private val coverage by qodanaCoverageDiscoveryFixture("GoCoverageInspection", case, projectDirName = "example.com/cover-single") { project ->
    val basePath = project.basePath!!
    GoSdkService.getInstance(project).setSdk(object : GoSdk {
      override fun getIcon(): Icon? = null
      override fun getVersion(): String? = null
      override fun getHomeUrl(): String = basePath
      override fun getSrcDir(): VirtualFile? =
        VirtualFileManager.getInstance().refreshAndFindFileByNioPath(Path.of(basePath).parent.parent)
      override fun getExecutable(): VirtualFile? = null
      override fun isValid(): Boolean = false
      override fun getMajorVersion(): GoSdkVersion = GoSdkVersion.GO_1_1
      override fun getVersionFilePath(): String? = null
      override fun getSdkRoot(): VirtualFile? = null
      override fun getRootsToAttach(): MutableCollection<VirtualFile> = mutableListOf()
      override fun toString(): String = "Test Go SDK"
    }, false)
  }

  @Test fun discoverCoverage(): Unit = coverage.runDiscovery()

  companion object {
    @JvmStatic
    fun data(): Collection<Case> = listOf(
      // All filenames at root
      Case("coverageOut", ReportLocation("report.out", "coverage.out")),
      Case("coverOut", ReportLocation("report.out", "cover.out")),
      Case("cOut", ReportLocation("report.out", "c.out")),
      Case("profileTxt", ReportLocation("report.out", "profile.txt")),
      Case("coverageTxt", ReportLocation("report.out", "coverage.txt")),
      Case("covTxt", ReportLocation("report.out", "cov.txt")),
      Case("profileCov", ReportLocation("report.out", "profile.cov")),
      Case("coverageCov", ReportLocation("report.out", "coverage.cov")),
      // All directories with coverage.out
      Case("coverageSubdir", ReportLocation("report.out", "coverage/coverage.out")),
      Case("dotCoverageSubdir", ReportLocation("report.out", ".coverage/coverage.out")),
      Case("buildDir", ReportLocation("report.out", "build/coverage.out")),
      Case("reportsDir", ReportLocation("report.out", "reports/coverage.out")),
      Case("resultsDir", ReportLocation("report.out", "test-results/coverage.out")),
      Case("artifactsDir", ReportLocation("report.out", "artifacts/coverage.out")),
      Case("binDir", ReportLocation("report.out", "bin/coverage.out")),
      Case("targetDir", ReportLocation("report.out", "target/coverage.out")),
      // Cross-directory filename combinations
      Case("coverOutInCoverage", ReportLocation("report.out", "coverage/cover.out")),
      Case("cOutInBuild", ReportLocation("report.out", "build/c.out")),
      Case("profileTxtInReports", ReportLocation("report.out", "reports/profile.txt")),
      Case("coverageTxtInTestResults", ReportLocation("report.out", "test-results/coverage.txt")),
      Case("covTxtInArtifacts", ReportLocation("report.out", "artifacts/cov.txt")),
      Case("profileCovInBin", ReportLocation("report.out", "bin/profile.cov")),
      Case("coverageCovInTarget", ReportLocation("report.out", "target/coverage.cov")),
      Case("coverOutInDotCoverage", ReportLocation("report.out", ".coverage/cover.out"))
    )
  }
}
