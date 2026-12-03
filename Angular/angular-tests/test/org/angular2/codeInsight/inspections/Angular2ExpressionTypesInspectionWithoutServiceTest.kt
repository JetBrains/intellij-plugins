package org.angular2.codeInsight.inspections

import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TsConfigFile
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2ExpressionTypesInspectionWithoutServiceTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("inspections/expressionType", serviceKind)

  @Throws(Exception::class)
  @BeforeEach
  fun setUp() {
    angular.fixture.enableInspections(Angular2TemplateInspectionsProvider(true))
  }

  @Test
  fun testAnyType() =
    angular.doHighlightingTest(Angular2TestModule.TS_LIB,
                       Angular2TestModule.ANGULAR_CORE_8_2_14,
                       configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testSlicePipe() =
    angular.doHighlightingTest(Angular2TestModule.TS_LIB,
                       Angular2TestModule.ANGULAR_CORE_8_2_14, Angular2TestModule.ANGULAR_COMMON_8_2_14)

  @Test
  fun testNgForOfQueryList() =
    angular.doHighlightingTest(Angular2TestModule.TS_LIB,
                       Angular2TestModule.ANGULAR_CORE_8_2_14, Angular2TestModule.ANGULAR_COMMON_8_2_14)

}