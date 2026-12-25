// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.polySymbols.query.polySymbolScope
import com.intellij.testFramework.LoggedErrorProcessor
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import org.angular2.Angular2TestModule.ANGULAR_CORE_15_1_5
import org.angular2.Angular2TsConfigFile
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.web.Angular2StaticSymbolScopes
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.EnumSet
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Highlights an ordinary Angular template many times. Each pass gets new static Angular symbols, as in a new IDE process.
 * The test starts no threads. Only the highlighting does.
 */
@TestApplication
@TestServiceKinds(TsKotlin)
class Angular2ConcurrentHighlightingReproTest(serviceKind: TypeScriptServiceKind) : Angular2HighlightingTestBase(serviceKind) {

  @Test
  fun testKeyEvents() {
    val passes = Integer.getInteger("repro.passes", 300)
    val failures = ConcurrentLinkedQueue<Pair<Int, Throwable>>()
    var pass = 0

    angular.doConfiguredTest(ANGULAR_CORE_15_1_5, fileContents = TEMPLATE, extension = "html",
                             configurators = listOf(Angular2TsConfigFile())) {
      doHighlighting()
      LoggedErrorProcessor.executeWith<RuntimeException>(object : LoggedErrorProcessor() {
        override fun processError(category: String, message: String, details: Array<out String>, t: Throwable?): Set<Action> {
          failures.add(pass to (t ?: AssertionError(message)))
          return EnumSet.noneOf(Action::class.java)
        }
      }) {
        repeat(passes) {
          pass = it
          installNewStaticSymbols()
          runInEdtAndWait { psiManager.dropPsiCaches() }
          try {
            doHighlighting()
          }
          catch (t: Throwable) {
            failures.add(pass to t)
          }
        }
      }
    }

    val roots = failures.map { (index, t) -> index to generateSequence(t) { it.cause }.last() }
    println("REPRO: passes=$passes, failed passes=${roots.map { it.first }.distinct().size}, errors=${roots.size}")
    roots.groupingBy { "${it.second.javaClass.name} at ${it.second.stackTrace.take(3)}" }.eachCount().forEach { (key, count) ->
      println("REPRO: $count x $key")
    }
    failures.firstOrNull()?.let { println("REPRO: first error in pass ${it.first}\n${it.second.stackTraceToString()}") }
    assertTrue(failures.isEmpty(), "${failures.size} errors in $passes passes")
  }

  @Suppress("UNCHECKED_CAST")
  private fun installNewStaticSymbols() {
    val field = Angular2StaticSymbolScopes::class.java.getDeclaredField("scopeLists").apply { isAccessible = true }
    val scopeLists = field.get(Angular2StaticSymbolScopes) as MutableMap<Any, Pair<List<PolySymbolScope>, List<PolySymbolScope>>>
    val newSymbols = Angular2StaticSymbolScopes.buildAllSymbolsForTests()
    scopeLists.entries.forEachIndexed { index, entry ->
      val symbols = newSymbols[index]
      val scope = polySymbolScope {
        provides(symbols.map { it.kind }.distinct())
        requiresResolve(false)
        initialize { addAll(symbols) }
      }
      entry.setValue(Pair(listOf(scope), listOf(scope, entry.value.second.last())))
    }
  }

  private companion object {
    val TEMPLATE = """
      <form (submit)="${'$'}any(${'$'}event)">
        <input type="text" (keydown.enter)="${'$'}any(${'$'}event)" (keyup.escape)="${'$'}any(${'$'}event)">
        <input type="text" (keydown.shift.tab)="${'$'}any(${'$'}event)" (blur)="${'$'}any(${'$'}event)">
        <textarea (keydown.control.s)="${'$'}any(${'$'}event)" (keyup.alt.f2)="${'$'}any(${'$'}event)"></textarea>
        <button type="button" (click)="${'$'}any(${'$'}event)" (keydown.alt.code.keyA)="${'$'}any(${'$'}event)">Save</button>
        <button type="button" (click)="${'$'}any(${'$'}event)" (keyup.space)="${'$'}any(${'$'}event)">Cancel</button>
      </form>
    """.trimIndent()
  }
}
