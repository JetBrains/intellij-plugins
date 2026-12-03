// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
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
class Angular2UsageHighlightingTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("usageHighlighting", serviceKind)

  @Test
  fun testPrivateComponentField() = angular.doUsageHighlightingTest()

  @Test
  fun testPublicComponentField() = angular.doUsageHighlightingTest()

  @Test
  fun testDirectiveInputFromField() = angular.doUsageHighlightingTest()

  @Test
  fun testDirectiveInputFromMapping() = angular.doUsageHighlightingTest()

  @Test
  fun testDirectiveInputFromTemplate() = angular.doUsageHighlightingTest()

  @Test
  fun testDirectiveSelectorFromDefinition() = angular.doUsageHighlightingTest()

  @Test
  fun testDirectiveSelectorFromUsage() = angular.doUsageHighlightingTest()

  @Test
  fun testDirectiveExportAsFromDefinition() = angular.doUsageHighlightingTest()

  @Test
  fun testDirectiveExportAsFromUsage() = angular.doUsageHighlightingTest()

  @Test
  fun testStructuralDirectiveWithNgTemplateSelectorFromBinding() = angular.doUsageHighlightingTest()

  @Test
  fun testStructuralDirectiveWithNgTemplateSelectorFromPlainAttr() = angular.doUsageHighlightingTest()

  @Test
  fun testStructuralDirectiveWithNgTemplateSelectorFromDefinition() = angular.doUsageHighlightingTest()

  @Test
  fun testModelSignalFromDeclaration() = angular.doUsageHighlightingTest()

  @Test
  fun testModelSignalFromUsage1() = angular.doUsageHighlightingTest()

  @Test
  fun testModelSignalFromUsage2() = angular.doUsageHighlightingTest()

  @Test
  fun testModelSignalFromUsage3() = angular.doUsageHighlightingTest()

  @Test
  fun testModelSignalAliasedFromDeclaration() = angular.doUsageHighlightingTest()

  @Test
  fun testModelSignalAliasedFromUsage1() = angular.doUsageHighlightingTest()

  @Test
  fun testModelSignalAliasedFromUsage2() = angular.doUsageHighlightingTest()

  @Test
  fun testModelSignalAliasedFromUsage3() = angular.doUsageHighlightingTest()

  @Test
  fun testInputAndSelectorFromSelector() = angular.doUsageHighlightingTest()

  @Test
  fun testInputAndSelectorFromInput() = angular.doUsageHighlightingTest()

  @Test
  fun testInputAndSelectorFromUsage() = angular.doUsageHighlightingTest()

  @Test
  fun testInputAndSelectorSeparateDirectivesFromInputField() = angular.doUsageHighlightingTest()

  @Test
  fun testInputAndSelectorSeparateDirectivesFromInputDecorator() = angular.doUsageHighlightingTest()

  @Test
  fun testInputAndSelectorSeparateDirectivesFromSelector1() = angular.doUsageHighlightingTest()

  @Test
  fun testInputAndSelectorSeparateDirectivesFromSelector2() = angular.doUsageHighlightingTest()

  @Test
  fun testInputAndSelectorNotImportedDirective() = angular.doUsageHighlightingTest()

  @Test
  fun testNgClass() = angular.doUsageHighlightingTest()
}