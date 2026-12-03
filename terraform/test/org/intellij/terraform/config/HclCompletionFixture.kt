// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.lang.Language
import com.intellij.openapi.project.Project
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import org.assertj.core.api.BDDAssertions.then
import org.intellij.terraform.tfCodeInsightFixture
import org.jetbrains.annotations.TestOnly
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import java.util.function.Predicate

/**
 * Creates a [HclCompletionFixture] on the module of [projectFixture].
 * [projectFixture] must come from `sharedCodeInsightProjectFixture()`. Declare it in a companion object, and declare the result as an
 * instance property.
 * [fileName] is the name of the file that the helpers configure.
 * [expectedLanguage] is the language that [HclCompletionFixture.doBasicCompletionTest] expects for that file.
 */
@TestOnly
fun hclCompletionFixture(
  projectFixture: TestFixture<Project>,
  fileName: String,
  expectedLanguage: Language,
): TestFixture<HclCompletionFixture> =
  testFixture("hclCompletionFixture") {
    val fixture = tfCodeInsightFixture(projectFixture).init()
    initialized(HclCompletionFixture(fixture, fileName, expectedLanguage)) {}
  }

/**
 * Creates a [HclCompletionFixture] for the `a.tf` file in the Terraform language.
 */
@TestOnly
fun tfCompletionFixture(projectFixture: TestFixture<Project>): TestFixture<HclCompletionFixture> =
  hclCompletionFixture(projectFixture, "a.tf", TerraformLanguage)

/**
 * The completion helpers of the HCL completion tests.
 * Each helper configures [fileName] with the text of the test, completes at the caret, and checks the result.
 */
@TestOnly
class HclCompletionFixture(
  val fixture: CodeInsightTestFixture,
  val fileName: String,
  private val expectedLanguage: Language,
) {
  /**
   * The invocation count of the basic completion in [doBasicCompletionTest].
   */
  var completeInvocationCount: Int = 1

  fun doTheOnlyVariantCompletionTest(textBefore: String, textAfter: String, itemAutoCompleted: Boolean) {
    fixture.configureByText(fileName, textBefore)
    val variants = fixture.completeBasic()
    if (itemAutoCompleted) {
      assertNull(variants)
    }
    fixture.checkResult(textAfter)
  }

  fun doBasicCompletionTest(text: String, expected: Collection<String>) {
    doBasicCompletionTest(text, expected.size, *expected.toTypedArray())
  }

  fun doBasicCompletionTest(text: String, expectedAllSize: Int, vararg expected: String) {
    doBasicCompletionTest(text, getPartialMatcher(expectedAllSize, *expected))
  }

  fun doBasicCompletionTest(text: String, vararg expected: String) {
    doBasicCompletionTest(text, getPartialMatcher(*expected))
  }

  fun doBasicCompletionTest(text: String, matcher: Predicate<Collection<String>>) {
    val psiFile = fixture.configureByText(fileName, text)
    assertEquals(expectedLanguage, psiFile.language)
    val elements = fixture.complete(CompletionType.BASIC, completeInvocationCount)
    assertNotNull(elements)
    val strings = fixture.lookupElementStrings
    assertNotNull(strings)
    assertTrue(matcher.test(strings!!), "Matcher expected to return true")
  }

  fun getPartialMatcher(expectedAllSize: Int, vararg expectedPart: String): Predicate<Collection<String>> {
    return Predicate { strings ->
      then(strings)
        .contains(*expectedPart)
        .hasSize(expectedAllSize)
      true
    }
  }

  fun getPartialMatcher(vararg expectedPart: String): Predicate<Collection<String>> {
    return Predicate { strings ->
      then(strings).contains(*expectedPart)
      true
    }
  }

  fun getPartialMatcher(expectedPart: Collection<String>): Predicate<Collection<String>> {
    return Predicate { strings ->
      then(strings).containsAll(expectedPart)
      true
    }
  }

  abstract class Matcher : Predicate<@JvmSuppressWildcards Collection<String>> {
    companion object {
      @JvmStatic
      fun and(first: Matcher, second: Matcher, vararg rest: Matcher): Matcher = object : Matcher() {
        override fun test(strings: Collection<String>): Boolean {
          if (!first.test(strings)) return false
          if (!second.test(strings)) return false
          for (matcher in rest) {
            if (!matcher.test(strings)) return false
          }
          return true
        }
      }

      @JvmStatic
      fun all(vararg unexpected: String): Matcher = object : Matcher() {
        override fun test(strings: Collection<String>): Boolean {
          then(strings).contains(*unexpected)
          return true
        }
      }

      @JvmStatic
      fun not(vararg unexpected: String): Matcher = object : Matcher() {
        override fun test(strings: Collection<String>): Boolean {
          then(strings).doesNotContain(*unexpected)
          return true
        }
      }
    }
  }
}
