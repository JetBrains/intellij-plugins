// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.navigation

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
class Angular2FindUsagesTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("navigation/findUsages", serviceKind)

  @Test
  fun testPrivateComponentField() = angular.doFindUsagesTest()

  @Test
  fun testPrivateComponentMethod() = angular.doFindUsagesTest()

  @Test
  fun testPrivateConstructorField() = angular.doFindUsagesTest()

  @Test
  fun testComponentCustomElementSelector() = angular.doFindUsagesTest()

  @Test
  fun testSlotComponentAttributeSelector() = angular.doFindUsagesTest()

  @Test
  fun testAttrVariable() = angular.doFindUsagesTest(extension = "html")

  @Test
  fun testExportAs() = angular.doFindUsagesTest()

  @Test
  fun testHostDirectiveOneTimeBinding() = angular.doFindUsagesTest(configureFileName = "mouseenter.directive.ts")

  @Test
  fun testDollarSymbolInInlineTemplate() = angular.doFindUsagesTest(configureFileName = "hello1.service.ts")

  @Test
  fun testComponentClassUsagesInTemplates() = angular.doFindUsagesTest()
}
