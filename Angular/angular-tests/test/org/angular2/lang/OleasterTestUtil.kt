// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.lang

import org.junit.jupiter.api.DynamicContainer
import org.junit.jupiter.api.DynamicNode
import org.junit.jupiter.api.DynamicTest

/**
 * Builds the dynamic tests of an Oleaster-style spec for a JUnit 6 `@TestFactory` method.
 * [definition] calls [describe], [it] and [beforeEach], as a spec for the JUnit 4 `OleasterRunner` does.
 *
 * Each [describe] becomes a [DynamicContainer], and each [it] becomes a [DynamicTest] with the same text.
 * A container lists its own tests first, and then its nested containers, in the order of the definition.
 * Before each test, the [beforeEach] blocks of the enclosing [describe] blocks run from the outermost to the innermost.
 */
fun oleasterTests(definition: () -> Unit): List<DynamicNode> {
  val root = SpecSuite(null, null)
  withSuite(root, definition)
  return root.toNodes()
}

/**
 * Defines a group of specs. The [block] runs at once, while [oleasterTests] builds the tests.
 */
fun describe(text: String, block: () -> Unit) {
  val parent = currentSuite()
  val suite = SpecSuite(parent, text)
  parent.children.add(suite)
  withSuite(suite, block)
}

/**
 * Defines a spec. The [block] runs when JUnit runs the test.
 */
fun it(text: String, block: () -> Unit) {
  currentSuite().specs.add(text to block)
}

/**
 * Defines a block that runs before each spec of the enclosing [describe] block and of its nested blocks.
 */
fun beforeEach(block: () -> Unit) {
  currentSuite().beforeEach.add(block)
}

private val suites = ThreadLocal<SpecSuite?>()

private fun currentSuite(): SpecSuite =
  checkNotNull(suites.get()) { "Call describe, it and beforeEach in the definition of oleasterTests" }

private fun withSuite(suite: SpecSuite, block: () -> Unit) {
  val previous = suites.get()
  suites.set(suite)
  try {
    block()
  }
  finally {
    suites.set(previous)
  }
}

private class SpecSuite(val parent: SpecSuite?, val text: String?) {
  val specs: MutableList<Pair<String, () -> Unit>> = mutableListOf()
  val children: MutableList<SpecSuite> = mutableListOf()
  val beforeEach: MutableList<() -> Unit> = mutableListOf()

  private val beforeEachChain: List<() -> Unit>
    get() = (parent?.beforeEachChain ?: emptyList()) + beforeEach

  fun toNodes(): List<DynamicNode> =
    specs.map { (text, block) ->
      DynamicTest.dynamicTest("it $text") {
        beforeEachChain.forEach { it() }
        block()
      }
    } + children.map { DynamicContainer.dynamicContainer(it.text!!, it.toNodes()) }
}
