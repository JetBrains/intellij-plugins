// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.inspections

import com.intellij.testFramework.junit5.TestApplication
import com.intellij.xml.analysis.XmlAnalysisBundle
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.angular2.inspections.AngularNgOptimizedImageInspection
import org.angular2.lang.Angular2Bundle
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2OptimizedImageDirectiveInspectionTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("inspections/ngSrc", serviceKind)

  @BeforeEach
  fun setUp() {
    angular.fixture.enableInspections(AngularNgOptimizedImageInspection())
  }

  @Test
  fun testConvert() {
    doMultiFileTest(Angular2Bundle.message("angular.quickfix.template.covert-to-ng-src.family"))
  }

  @Test
  fun testAddWidthHeight() {
    doMultiFileTest(Angular2Bundle.message("angular.quickfix.template.create-height-width-attributes.name"))
  }

  @Test
  fun testAddFill() {
    doMultiFileTest(Angular2Bundle.message("angular.quickfix.template.create-attribute.name", AngularNgOptimizedImageInspection.FILL_ATTR))
  }

  @Test
  fun testAddWidth() {
    doMultiFileTest(Angular2Bundle.message("angular.quickfix.template.create-attribute.name", AngularNgOptimizedImageInspection.WIDTH_ATTR))
  }

  @Test
  fun testRemoveWidth() {
    doMultiFileTest(XmlAnalysisBundle.message("xml.quickfix.remove.attribute.text", AngularNgOptimizedImageInspection.WIDTH_ATTR))
  }

  private fun doMultiFileTest(intention: String) {
    angular.doConfiguredTest(Angular2TestModule.ANGULAR_CORE_15_1_5, Angular2TestModule.ANGULAR_COMMON_15_1_5, dir = true,
                     configureFileName = "main.component.html", checkResult = true) {
      checkHighlighting()
      launchAction(findSingleIntention(intention))
    }
  }

}