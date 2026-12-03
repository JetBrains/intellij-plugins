// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule.ANGULAR_CORE_17_3_0
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.angular2Fixture
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin)
class Angular2AttributeNameCompletionTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("completion/attributeName", serviceKind)

  @BeforeEach
  fun setUp() {
    angular.enableIdempotenceChecksOnEveryCache()
  }

  @Test
  fun testEventWithExistingValue() =
    doTypingTest("d\n")

  @Test
  fun testEventWithoutValue() =
    doTypingTest("ck\n")

  @Test
  fun testModifierWithExistingValue() =
    angular.doEditorTypingTest(dir = true, extension = "html", checkResult = false,
                               after = { checkResultByFile("${angular.testName}/${angular.testName}_after.html") }) {
      completeBasic()
      type("sto\n")
    }

  @Test
  fun testKeyEventModifiersWithExistingValue() =
    doTypingTest("al\n", "ent\n")

  @Test
  fun testKeyEventModifierBeforeExistingModifier() =
    doTypingTest("al\n")

  @Test
  fun testCanonicalKeyEventWithExistingValue() =
    doTypingTest("al\n", "ent\n")

  @Test
  fun testAttributeBindingWithExistingValue() =
    doTypingTest("aria-la\n")

  private fun doTypingTest(vararg toType: String) =
    angular.doEditorTypingTest(ANGULAR_CORE_17_3_0, extension = "html") {
      completeBasic()
      toType.forEach { type(it) }
    }
}
