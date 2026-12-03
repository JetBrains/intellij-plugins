// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.inspections

import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.Angular2TsConfigFile
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.angular2.angular2Fixture
import org.angular2.inspections.AngularInaccessibleSymbolInspection
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2InaccessibleMemberAotQuickFixesTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("inspections/inaccessibleSymbol", serviceKind)

  @Test
  fun testPrivateFieldFix() {
    doMultiFileTest("private.html", "private<caret>Used")
  }

  @Test
  fun testPrivateFieldInlineFix() {
    doMultiFileTest("private-inline.ts", "private<caret>Used")
  }

  @Test
  fun testPrivateGetterFix() {
    doMultiFileTest("private.html", "private<caret>UsedGet")
  }

  @Test
  fun testPrivateConstructorFieldFix() {
    doMultiFileTest("private.html", "private<caret>Field")
  }

  @Test
  fun testPrivateConstructorDecoratedFieldFix() {
    doMultiFileTest("private.html", "private<caret>Field")
  }

  @Test
  fun testPrivateConstructorDecoratedFieldFix2() {
    doMultiFileTest("private.html", "private<caret>Field")
  }

  @Test
  fun testPrivateInputFix() {
    doMultiFileTest("private-input.ts", "[private<caret>Field]", "public",
                    strict = true)
  }

  @Test
  fun testProtectedInputFix() {
    doMultiFileTest("protected-input.ts", "[protected<caret>Field]", "public",
                    strict = true)
  }

  @Test
  fun testReadonlyInputFix() {
    doMultiFileTest("readonly-input.ts", "[readonly<caret>Field]", hint = "Remove readonly modifier",
                    strict = true)
  }

  private fun doMultiFileTest(
    fileName: String, signature: String, accessType: String = "protected", hint: String = "Make '$accessType'",
    strict: Boolean = false,
  ) {
    angular.fixture.enableInspections(AngularInaccessibleSymbolInspection::class.java)
    angular.doConfiguredTest(Angular2TestModule.ANGULAR_CORE_13_3_5, dir = true, configureFileName = fileName,
                     checkResult = true, configurators = listOfNotNull(Angular2TsConfigFile(strict))) {
      setCaresAboutInjection(false)
      moveToOffsetBySignature(signature)
      val intentionAction = filterAvailableIntentions(hint)
                              .firstOrNull()
                            ?: throw IllegalStateException("\"$hint\" not in " + availableIntentions.map { it.text })
      launchAction(intentionAction)
    }
  }
}
