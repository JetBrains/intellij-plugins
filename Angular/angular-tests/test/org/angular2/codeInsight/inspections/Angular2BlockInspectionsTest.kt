// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.inspections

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
import org.angular2.inspections.AngularIncorrectBlockUsageInspection
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2BlockInspectionsTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("inspections/blocks", serviceKind)

  @Test
  fun testUnknown() = doHighlightingTest()

  @Test
  fun testMisplaced() = doHighlightingTest()

  @Test
  fun testMultipleElse() = doHighlightingTest()

  @Test
  fun testElseNotLast() = doHighlightingTest()

  @Test
  fun testElseWithParameters() = doHighlightingTest()

  @Test
  fun testIfParameters() = doHighlightingTest()

  @Test
  fun testElseIfParameters() = doHighlightingTest()

  @Test
  fun testMultipleEmpty() = doHighlightingTest()

  @Test
  fun testEmptyWithParameters() = doHighlightingTest()

  @Test
  fun testMultipleError() = doHighlightingTest()

  @Test
  fun testErrorWithParameters() = doHighlightingTest()

  @Test
  fun testMultiplePlaceholder() = doHighlightingTest()

  @Test
  fun testMultipleLoading() = doHighlightingTest()

  @Test
  fun testMultipleDefault() = doHighlightingTest()

  @Test
  fun testDefaultWithParameters() = doHighlightingTest()

  fun testDefaultNever() = doHighlightingTest(Angular2TestModule.ANGULAR_CORE_21_2_0)

  @BeforeEach
  fun setUp() {
    angular.fixture.enableInspections(AngularIncorrectBlockUsageInspection())
  }

  private fun doHighlightingTest(coreModule: Angular2TestModule = Angular2TestModule.ANGULAR_CORE_17_3_0) {
    angular.doConfiguredTest(coreModule, Angular2TestModule.ANGULAR_COMMON_17_3_0,
                     extension = "html", checkResult = false) {
      checkHighlighting()
    }
  }

}