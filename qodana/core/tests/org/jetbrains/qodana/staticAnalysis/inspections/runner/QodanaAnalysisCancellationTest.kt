package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.Disposable
import com.intellij.openapi.components.service
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.util.registry.Registry
import com.intellij.packageChecker.model.exceptions.AnalysisException
import com.intellij.packageChecker.model.exceptions.PackageCheckerHeadlessAnalysisException
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.TestDisposable
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.jetbrains.qodana.QodanaBundle
import org.jetbrains.qodana.registry.QodanaRegistry
import org.jetbrains.qodana.staticAnalysis.packageChecker.PackageCheckerInspectListener
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
class QodanaAnalysisCancellationTest {
  companion object {
    private val projectFixture = projectFixture()
  }

  private val project get() = projectFixture.get()

  @TestDisposable
  lateinit var testRootDisposable: Disposable

  @Test
  fun testQodanaAnalysisCancellationHookIsConsumedOnce() {
    val firstCause = Throwable("first")
    val secondCause = Throwable("second")
    val cancellationRequests = mutableListOf<Pair<String, Throwable?>>()

    project.service<QodanaAnalysisCancellationService>().registerHook { message: String, cause: Throwable? ->
      cancellationRequests += message to cause
    }

    try {
      assertTrue(project.service<QodanaAnalysisCancellationService>().requestCancel("first", firstCause))
      assertTrue(project.service<QodanaAnalysisCancellationService>().requestCancel("second", secondCause))
      assertEquals(listOf("first" to firstCause), cancellationRequests)

      project.service<QodanaAnalysisCancellationService>().removeHook()

      assertFalse(project.service<QodanaAnalysisCancellationService>().requestCancel("third"))
    }
    finally {
      project.service<QodanaAnalysisCancellationService>().removeHook()
    }
  }

  @Test
  fun testPackageCheckerInspectListenerRequestsCancellation() {
    val failure = PackageCheckerHeadlessAnalysisException("failed", Throwable("boom"))
    val cancellationRequests = mutableListOf<Pair<String, Throwable?>>()

    project.service<QodanaAnalysisCancellationService>().registerHook { message: String, cause: Throwable? ->
      cancellationRequests += message to cause
    }

    try {
      PackageCheckerInspectListener().inspectionFailed("toolId", failure, null, project)

      assertEquals(1, cancellationRequests.size)
      assertEquals(PackageCheckerInspectListener.PACKAGE_CHECKER_QODANA_CANCELLATION_MESSAGE, cancellationRequests.single().first)
      val reportedFailure = cancellationRequests.single().second as? QodanaReportedFailureException
      assertNotNull(reportedFailure)
      assertEquals(PACKAGE_CHECKER_EXIT_CODE, reportedFailure?.exitCode)
      assertSame(failure, reportedFailure?.cause)
    }
    finally {
      project.service<QodanaAnalysisCancellationService>().removeHook()
    }
  }

  @Test
  fun testPackageCheckerInspectListenerIgnoresGenericAnalysisException() {
    val cancellationRequests = mutableListOf<Pair<String, Throwable?>>()

    project.service<QodanaAnalysisCancellationService>().registerHook { message: String, cause: Throwable? ->
      cancellationRequests += message to cause
    }

    try {
      PackageCheckerInspectListener().inspectionFailed("toolId", AnalysisException("failed"), null, project)

      assertTrue(cancellationRequests.isEmpty())
    }
    finally {
      project.service<QodanaAnalysisCancellationService>().removeHook()
    }
  }

  @Test
  fun testPackageCheckerInspectListenerReportsWarningWhenCancellationIsDisabled() {
    Registry.get(QodanaRegistry.PACKAGE_CHECKER_CANCEL_ON_FAILURE_KEY).setValue(false, testRootDisposable)
    val cancellationRequests = mutableListOf<Pair<String, Throwable?>>()
    val warnings = mutableListOf<String>()
    val failure = PackageCheckerHeadlessAnalysisException("failed", Throwable("boom"))

    project.service<QodanaAnalysisCancellationService>().registerHook(
      cancellation = { message, cause -> cancellationRequests += message to cause },
      logger = warnings::add,
    )

    try {
      PackageCheckerInspectListener().inspectionFailed("toolId", failure, null, project)
      PackageCheckerInspectListener().inspectionFailed("toolId", failure, null, project)

      assertTrue(cancellationRequests.isEmpty())
      assertEquals(listOf(QodanaBundle.message("warning.package.checker.failure")), warnings)
    }
    finally {
      project.service<QodanaAnalysisCancellationService>().removeHook()
    }
  }

  @Test
  fun testDirectQodanaCancellationKeepsWrapperForReporting() {
    val cause = PackageCheckerHeadlessAnalysisException("failed", Throwable("boom"))
    val cancellation = QodanaCancellationException(PackageCheckerInspectListener.PACKAGE_CHECKER_QODANA_CANCELLATION_MESSAGE)
    cancellation.initCause(cause)

    assertSame(cancellation, cancellationThrowableToReport(cancellation))
  }

  @Test
  fun testProcessCanceledExceptionKeepsQodanaCancellationWrapperForReporting() {
    val cause = PackageCheckerHeadlessAnalysisException("failed", Throwable("boom"))
    val cancellation = QodanaCancellationException(PackageCheckerInspectListener.PACKAGE_CHECKER_QODANA_CANCELLATION_MESSAGE)
    cancellation.initCause(cause)
    val exception = ProcessCanceledException(cancellation)

    assertSame(cancellation, cancellationThrowableToReport(exception))
  }
}
