// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.navigation

import com.intellij.codeInsight.navigation.actions.GotoDeclarationOrUsageHandler2
import com.intellij.polySymbols.testFramework.checkGTDUOutcome
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2GotoDeclarationTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("navigation/declaration", serviceKind)

  @Test
  fun testExportAs() = angular.doGotoDeclarationTest("exportAs: \"<caret>test\"")

  @Test
  fun testExportAsWithSpaces() = angular.doGotoDeclarationTest("exportAs: \"foo, <caret>test \"")

  @Test
  fun testExportAsHostDirectives() = angular.doGotoDeclarationTest("exportAs: \"<caret>bold\"")

  @Test
  fun testComponentStandardElementSelector() = angular.doConfiguredTest {
    checkGTDUOutcome(GotoDeclarationOrUsageHandler2.GTDUOutcome.GTD)
  }

  @Test
  fun testComponentStandardAttributeSelector() = angular.doConfiguredTest {
    checkGTDUOutcome(GotoDeclarationOrUsageHandler2.GTDUOutcome.GTD)
  }

  @Test
  fun testEventHandlerOverride() = angular.doGotoDeclarationTest(
    "@Output(\"<caret>complete\")", extension = "html", dir = true, expectedFileName = "comp.ts")

  @Test
  fun testBindingOverride() = angular.doGotoDeclarationTest(
    "@Input(\"<caret>model\")", extension = "html", dir = true, expectedFileName = "comp.ts")

  @Test
  fun testOneTimeBindingAttribute() = angular.doGotoDeclarationTest(
    "<caret>color: ThemePalette", Angular2TestModule.ANGULAR_MATERIAL_7_2_1, extension = "html", expectedFileName = "color.d.ts")

  @Test
  fun testDirectiveInputDecoratedField() = angular.doGotoDeclarationTest("<caret>input: string")

  @Test
  fun testDirectiveInputFieldDecoratorString() = angular.doGotoDeclarationTest("@Input(\"<caret>aliased\")")

  @Test
  fun testDirectiveInputFieldDecoratorObject() = angular.doGotoDeclarationTest("alias: \"<caret>aliased\"")

  @Test
  fun testDirectiveInputForwarded() = angular.doGotoDeclarationTest("<caret>input: string")

  @Test
  fun testDirectiveInputMappedString() = angular.doGotoDeclarationTest("\"input: <caret>aliased\"")

  @Test
  fun testDirectiveInputMappedObject() = angular.doGotoDeclarationTest("alias: \"<caret>aliased\"")

  @Test
  fun testDirectiveInputVirtual() = angular.doGotoDeclarationTest("<caret>virtual")

  @Test
  fun testDirectiveOutputDecoratedField() = angular.doGotoDeclarationTest("<caret>output: EventEmitter<String>")

  @Test
  fun testDirectiveOutputFieldDecorator() = angular.doGotoDeclarationTest("@Output(\"<caret>aliased\")")

  @Test
  fun testDirectiveOutputForwarded() = angular.doGotoDeclarationTest("<caret>output: EventEmitter<String>")

  @Test
  fun testDirectiveOutputMapped() = angular.doGotoDeclarationTest("outputs: [\"output : <caret>aliased\"]")

  @Test
  fun testDirectiveOutputVirtual() = angular.doGotoDeclarationTest("outputs: [\"<caret>virtual\"],")

  @Test
  fun testHostDirectiveInputForwarded() = angular.doGotoDeclarationTest("@Input(\"<caret>aliased\")")

  @Test
  fun testHostDirectiveInputMapped() = angular.doGotoDeclarationTest("inputs: [\"aliased: <caret>aliasedTwice\"]")

  @Test
  fun testHostDirectiveOutputForwarded() = angular.doGotoDeclarationTest("@Output(\"<caret>aliased\")")

  @Test
  fun testHostDirectiveOutputMapped() = angular.doGotoDeclarationTest("outputs: [\"aliased: <caret>aliasedTwice\"]")

  @Test
  fun testForBlockImplicitVariable() = angular.doGotoDeclarationTest("<!--target--><caret>@for",
                                                             Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "html")

  @Test
  fun testPrivateSetter() = angular.doGotoDeclarationTest("get <caret>bar(): number")

}