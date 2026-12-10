// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.progress.ProcessCanceledException
import kotlinx.coroutines.CancellationException
import org.jetbrains.qodana.QodanaBundle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Regression tests for a hang where the platform logger's rethrow of a control-flow exception skipped the caller's
 * `exitProcess`. Returning at all is what each of these proves: phrasing a terminal failure must never rethrow.
 */
class QodanaTerminalErrorTest {
  private fun shown(e: Throwable): String? = consoleMessage(e, memoryVerdict(e))

  private fun logged(e: Throwable): Pair<String, Throwable?> = logRecord(e, memoryVerdict(e))

  @Test
  fun `a cancellation is reported as-is`() {
    // IndicatorCancellationException (the culprit) is package-private; a plain CancellationException is its supertype.
    assertEquals("simulated indicator cancellation", shown(CancellationException("simulated indicator cancellation")))
  }

  @Test
  fun `a ProcessCanceledException is reported via its wrapped QodanaCancellationException reason`() {
    assertEquals("license expired", shown(ProcessCanceledException(QodanaCancellationException("license expired"))))
  }

  @Test
  fun `a configuration error is reported as itself, not as a Qodana bug, and keeps its trace in the log`() {
    val e = QodanaConfigurationException("Directory 'nope' does not exist")

    assertEquals("Directory 'nope' does not exist", shown(e))
    // The console shows only the message. The log keeps the cause and the trace, because the error can come from deep in a run.
    assertEquals(e, logged(e).second)
  }

  @Test
  fun `a QodanaException is reported with a readable message, and keeps its trace in the log`() {
    val boom = QodanaException("boom")

    assertEquals("Qodana exited abnormally because: boom", shown(boom))
    assertEquals(boom, logged(boom).second)
  }

  @Test
  fun `an internal fault is reported as a Qodana bug, not as a stack trace`() {
    val message = shown(RuntimeException("kaboom")).orEmpty()

    assertTrue(message.contains("internal error"), message)
    assertTrue(message.contains("jb.gg/qodana-issue"), message)
    // The throwable identifies the fault, so it must precede the log pointer rather than land in its argument slot.
    assertTrue(message.indexOf("java.lang.RuntimeException: kaboom") < message.indexOf("idea.log"), message)
  }

  @Test
  fun `an internal fault with no message is identified by its class name, not by null`() {
    val message = shown(RuntimeException()).orEmpty()

    assertTrue(message.contains("internal error"), message)
    assertTrue(message.contains(RuntimeException::class.java.name), message)
    assertFalse(message.contains("null"), message)
  }

  @Test
  fun `an anonymous internal fault is still identified, though its simple name is empty`() {
    val e = object : RuntimeException("boom") {}
    // The pathological case this guards against: Class.getSimpleName() is contractually "" for an anonymous class.
    assertTrue(e.javaClass.simpleName.isEmpty(), e.javaClass.simpleName)

    val message = shown(e).orEmpty()

    assertTrue(message.contains("internal error"), message)
    assertTrue(message.contains(e.javaClass.name), message)
  }

  @Test
  fun `an abort with no recorded reason is reported in our own words, with its trace in the log`() {
    // A bare ProcessCanceledException has no message, so rendering it would put its class name on the console. The
    // trace goes to the log as text: Logger.ensureNotControlFlow replaces a control-flow throwable with a synthetic one.
    val abort = ProcessCanceledException()

    assertEquals(QodanaBundle.message("cli.run.cancelled"), shown(abort))
    val (message, thrown) = logged(abort)
    assertNull(thrown)
    assertTrue(message.contains("\tat "), message)
  }
}
