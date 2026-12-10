package org.jetbrains.qodana.jvm.coverage

import com.intellij.testFramework.IdeaTestUtil
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.util.lang.JavaVersion
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.QodanaCoverageInspectionFixture
import org.jetbrains.qodana.staticAnalysis.inspections.coverage.qodanaCoverageDiscoveryFixture

/**
 * A JVM coverage auto-discovery fixture: [qodanaCoverageDiscoveryFixture] for `JvmCoverageInspection`
 * with a mock JDK 17, which the opened project needs to be a valid Java module.
 */
internal fun jvmCoverageDiscoveryFixture(case: QodanaCoverageInspectionFixture.Case): TestFixture<QodanaCoverageInspectionFixture> =
  qodanaCoverageDiscoveryFixture("JvmCoverageInspection", case, jdk = { IdeaTestUtil.getMockJdk(JavaVersion.compose(17)) })
