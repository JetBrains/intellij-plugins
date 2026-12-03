// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.polySymbols.testFramework.checkLookupItems
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.ANGULAR_CORE_21_2_0
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None)
class Angular2CompletionAutoPopupTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("completionAutoPopup", serviceKind)

  @Test
  fun testForBlockTyping1() =
    angular.doEditorTypingTest(Angular2TestModule.ANGULAR_CORE_17_3_0) {
      type("item ")

      // "of" keyword completion popup should show
      assertLookupShown()
      type("\n")

      // vars completion should show
      assertLookupShown()
      type("item\n; ")

      // "track" keyword completion popup should show
      assertLookupShown()
      type("\nit")

      // vars completion popup should show
      assertLookupShown()
      type("\n.")

      // properties completion popup should show
      assertLookupShown()
      type("na\n; ")

      // "let" keyword completion popup should show
      assertLookupShown()
      type("\nindex ")

      // "=" completion popup should show
      assertLookupShown()
      type("\n")

      // implicit vars completion popup should show
      assertLookupShown()
      type("\$in\n")
    }

  @Test
  fun testForBlockTyping2() =
    angular.doEditorTypingTest(Angular2TestModule.ANGULAR_CORE_17_3_0) {
      type("item ")

      // "of" keyword completion popup should show
      assertLookupShown()
      type("of ")

      // vars completion should show
      assertLookupShown()
      type("items; ")

      // "track" keyword completion popup should show
      assertLookupShown()
      type("track ")

      // vars completion popup should show
      assertLookupShown()
      type("item.name; ")

      // "let" keyword completion popup should show
      assertLookupShown()
      type("let index ")

      // "=" completion popup should show
      assertLookupShown()
      type("= ")

      // implicit vars completion popup should show
      assertLookupShown()
    }

  @Test
  fun testDeferBlockTyping() =
    angular.doEditorTypingTest(Angular2TestModule.ANGULAR_CORE_19_2_0, extension = "html") {
      type("prefetch ")
      assertLookupShown()

      type("o\n")
      assertLookupShown()

      type("ho\n")
      assertLookupNotShown()

      type("; hydrate ")
      assertLookupShown()

      type("n\n")
      assertLookupNotShown()
    }

  @Test
  fun testCompletionInExpression() {
    angular.doEditorTypingTest(
      Angular2TestModule.ANGULAR_CORE_13_3_5, Angular2TestModule.ANGULAR_CDK_14_2_0, dir = true,
      before = {
        checkLookupItems(renderPriority = true, renderTypeText = true)
      }
    ) {
      // Export from other file
      type("kThemes\n")
      type(".")
      assertLookupShown()
      type("l\n;")

      // Local symbol
      type("CdkColors")
      completeBasic()
      type(".")
      assertLookupShown()
      type("re\n;")

      // Global symbol
      type("Ma")
      completeBasic()
      type("th\n")
      type(".")
      assertLookupShown()
      type("ab\n")
    }
  }

  @Test
  fun testKeyupCodeModifierTyping() =
    angular.doEditorTypingTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "html", checkResult = false) {
      type("(keyup.")
      checkLookupItems { it.lookupString.endsWith(".") }
      type("al\n")
      checkLookupItems { it.lookupString.endsWith(".") }
      type("co\n")
      checkLookupItems()
    }

  @Test
  fun testComponentLifecycleHooks() =
    angular.doEditorTypingTest(ANGULAR_CORE_21_2_0, extension = "ts") {
      type("ngOnCh\n")
    }

  @Test
  fun testComponentLifecycleHooksV_17() =
    angular.doEditorTypingTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "ts") {
      type("ngOnCh\n")
    }

}