// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.html.NAMESPACE_HTML
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.css.CSS_PSEUDO_ELEMENTS
import com.intellij.polySymbols.html.HTML_ATTRIBUTES
import com.intellij.polySymbols.query.PolySymbolQueryExecutor
import com.intellij.polySymbols.query.PolySymbolQueryExecutorFactory
import com.intellij.polySymbols.webTypes.impl.WebTypesDefinitionsEP
import com.intellij.polySymbols.webTypes.readWebTypes
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.PerformanceUnitTest
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.StressTestApplication
import com.intellij.testFramework.junit5.fixture.testNameFixture
import com.intellij.tools.ide.metrics.benchmark.Benchmark
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.bytebuddy.agent.ByteBuddyAgent
import org.angular2.lang.Angular2LangUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import java.lang.instrument.Instrumentation
import java.lang.management.ManagementFactory
import java.lang.ref.Reference
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.IdentityHashMap

/**
 * Measures the static Angular symbols: the time and the memory to load them, and the time to query them.
 *
 * The static Angular symbols are the symbols that do not come from the project code, such as the blocks,
 * `ngNonBindable` or `::ng-deep`. Now the embedded Angular web-types files hold them.
 * The tests [testLoad] and [testRetainedSize] read these files through [loadStaticSymbols] and [staticSymbolRoots].
 * A change of the source of the static symbols must change only these two functions.
 * The query tests use only the query API, so they compare the old and the new source directly.
 *
 * Each test logs its figures with the [BASELINE_PREFIX] prefix.
 */
@PerformanceUnitTest
@StressTestApplication
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class Angular2StaticSymbolsPerformanceTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)
  private val testName by testNameFixture(lowerCaseFirstLetter = false)

  /**
   * The first queries of the run. The figure includes the load of the static symbols only if no other test loaded them before.
   * So the test runs first in the class.
   */
  @Test
  @Order(1)
  fun testFirstQueries(): Unit = timeoutRunBlocking {
    val file = configureProject()
    report("first queries, ms", measureMillis { runQueries(file) })
    report("allocated bytes of the queries with a new executor", allocatedBytes { runQueries(file) })
    Benchmark.newBenchmark(testName) { runQueries(file) }
      .warmupIterations(WARMUP_ITERATIONS)
      .attempts(ATTEMPTS)
      .start()
  }

  @Test
  @Order(2)
  fun testRepeatedQueries(): Unit = timeoutRunBlocking {
    val file = configureProject()
    val executor = runReadActionBlocking { PolySymbolQueryExecutorFactory.create(file, false) }
    runQueries(executor)
    report("allocated bytes of the queries with the same executor", allocatedBytes { runQueries(executor) })
    Benchmark.newBenchmark(testName) { repeat(REPEATS) { runQueries(executor) } }
      .warmupIterations(WARMUP_ITERATIONS)
      .attempts(ATTEMPTS)
      .start()
  }

  @Test
  @Order(3)
  fun testLoad() {
    report("allocated bytes of one load", allocatedBytes { loadStaticSymbols() })
    Benchmark.newBenchmark(testName) { loadStaticSymbols() }
      .warmupIterations(WARMUP_ITERATIONS)
      .attempts(ATTEMPTS)
      .start()
  }

  @Test
  @Order(4)
  fun testRetainedSize() {
    val roots = staticSymbolRoots()
    report("static symbol sources", roots.size.toLong())
    report("retained bytes", retainedSize(roots))
  }

  /**
   * Loads all static Angular symbols from their source, as the IDE does on the first query.
   * Now it parses each embedded Angular web-types file again.
   */
  private fun loadStaticSymbols(): List<Any> =
    angularWebTypes().map { ep ->
      ep.pluginDescriptor.pluginClassLoader!!.getResourceAsStream(ep.source!!)!!.readWebTypes()
    }

  /**
   * Gives the objects that hold the static Angular symbols for the application lifetime.
   * Now these are the parsed embedded Angular web-types files.
   */
  private fun staticSymbolRoots(): List<Any> =
    angularWebTypes().map { it.loadWebTypes() }

  private fun angularWebTypes(): List<WebTypesDefinitionsEP> =
    WebTypesDefinitionsEP.EP_NAME.extensionList
      .filter { it.pluginDescriptor.pluginId.idString == ANGULAR_PLUGIN_ID }
      .also { assertEquals(ANGULAR_WEB_TYPES_FILES, it.size, "The number of the Angular web-types files") }

  private suspend fun configureProject(): PsiFile {
    myFixture.addFileToProject("package.json", """{ "dependencies": { "@angular/core": "$ANGULAR_VERSION" } }""")
    myFixture.addFileToProject("node_modules/@angular/core/package.json", """{ "name": "@angular/core", "version": "$ANGULAR_VERSION" }""")
    myFixture.addFileToProject(TEMPLATE, "")
    withContext(Dispatchers.EDT) {
      UIUtil.dispatchAllInvocationEvents()
    }
    // The fixture refreshes the file system with a write action, so find the file before the read action.
    val virtualFile = myFixture.tempDirFixture.getFile(TEMPLATE)!!
    val file = runReadActionBlocking { PsiManager.getInstance(myFixture.project).findFile(virtualFile)!! }
    runReadActionBlocking {
      assertTrue(Angular2LangUtil.isAngular2Context(file), "Angular context")
      val blocks = PolySymbolQueryExecutorFactory.create(file, false).listSymbolsQuery(NG_BLOCKS, false).run().map { it.name }
      assertTrue(blocks.containsAll(listOf("if", "for", "defer", "let")), "Angular blocks: $blocks")
    }
    return file
  }

  private fun runQueries(file: PsiFile) {
    runReadActionBlocking {
      runQueries(PolySymbolQueryExecutorFactory.create(file, false))
    }
  }

  /**
   * Runs the queries of the static Angular symbols that the editor of a template needs.
   */
  private fun runQueries(executor: PolySymbolQueryExecutor) {
    runReadActionBlocking {
      executor.listSymbolsQuery(NG_BLOCKS, true).run()
      for (name in BLOCK_NAMES) {
        executor.nameMatchQuery(NG_BLOCKS, name).run()
      }
      executor.codeCompletionQuery(NG_BLOCKS, "", 0).run()
      executor.nameMatchQuery(HTML_ATTRIBUTES, ATTR_NG_NON_BINDABLE).run()
      executor.nameMatchQuery(HTML_ATTRIBUTES, "ngProjectAs").run()
      executor.nameMatchQuery(CSS_PSEUDO_ELEMENTS, "ng-deep").run()
      executor.nameMatchQuery(HTML_EVENTS, "pan").run()
      executor.listSymbolsQuery(NG_COMPONENT_LIFECYCLE_HOOKS, false).run()
      executor.listSymbolsQuery(NG_TEMPLATE_BINDING_KEYWORDS, false).run()
    }
  }

  private fun report(name: String, value: Long) {
    println("$BASELINE_PREFIX $testName, $name: $value")
  }

  private inline fun measureMillis(action: () -> Unit): Long {
    val start = System.nanoTime()
    action()
    return (System.nanoTime() - start) / 1_000_000
  }

  private inline fun allocatedBytes(action: () -> Unit): Long {
    val threadBean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    val before = threadBean.currentThreadAllocatedBytes
    action()
    return threadBean.currentThreadAllocatedBytes - before
  }

  private companion object {
    const val BASELINE_PREFIX = "ANGULAR-STATIC-SYMBOLS"
    const val ANGULAR_PLUGIN_ID = "AngularJS"
    const val ANGULAR_WEB_TYPES_FILES = 15
    const val ANGULAR_VERSION = "22.0.0"
    const val TEMPLATE = "src/app.component.html"
    const val WARMUP_ITERATIONS = 5
    const val ATTEMPTS = 20
    const val REPEATS = 100

    val BLOCK_NAMES = listOf("if", "else if", "else", "for", "empty", "switch", "case", "defer", "placeholder", "let")
    val HTML_EVENTS: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "events"]

    val instrumentation: Instrumentation by lazy { ByteBuddyAgent.install() }
    val instanceFields = HashMap<Class<*>, List<Field>>()

    /**
     * The sum of the shallow sizes of the objects that [roots] own.
     *
     * The walk follows the instance fields and the array elements of an owned object.
     * An owned object is an object of the symbol definitions, a string, a boxed value, a collection or an array.
     * The walk does not follow a [Reference] referent.
     * It stops at each other object, such as a class, a plugin descriptor or a project, and does not count it.
     */
    fun retainedSize(roots: Collection<Any>): Long {
      val visited = IdentityHashMap<Any, Unit>()
      val queue = ArrayDeque(roots)
      var total = 0L
      while (true) {
        val value = queue.removeFirstOrNull() ?: return total
        if (visited.put(value, Unit) != null) continue
        total += instrumentation.getObjectSize(value)
        if (value is Array<*>) {
          value.forEach { if (it != null && isOwned(it)) queue += it }
          continue
        }
        for (field in instanceFields(value.javaClass)) {
          val child = field.get(value) ?: continue
          if (isOwned(child)) queue += child
        }
      }
    }

    private fun isOwned(value: Any): Boolean {
      val valueClass = value.javaClass
      val name = valueClass.name
      return valueClass.isArray
             || value is String
             || value is Number
             || value is Boolean
             || name.startsWith("java.util.")
             || name.startsWith("com.intellij.util.containers.")
             || name.startsWith("com.intellij.polySymbols.webTypes.json.")
    }

    private fun instanceFields(valueClass: Class<*>): List<Field> = instanceFields.getOrPut(valueClass) {
      generateSequence(valueClass) { it.superclass }
        .takeWhile { it != Any::class.java && it != Reference::class.java }
        .flatMap { it.declaredFields.asSequence() }
        .filter { !Modifier.isStatic(it.modifiers) && !it.type.isPrimitive }
        .onEach { it.isAccessible = true }
        .toList()
    }
  }
}
