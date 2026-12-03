package org.angular2.library.forms

import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2FormsHighlightingTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("library/forms/highlighting", serviceKind)

  @Test
  fun testNestedFormGroup() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0,
                       checkInjections = true)

  @Test
  fun testNestedFormArray() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0,
                       checkInjections = true)

  @Test
  fun testNestedFormGroupSemantic() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0,
                       checkSymbolNames = true, checkWarnings = false, checkWeakWarnings = false,
                       checkInjections = true)

  @Test
  fun testNestedFormArraySemantic() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0,
                       checkSymbolNames = true, checkWarnings = false, checkWeakWarnings = false,
                       checkInjections = true)

  @Test
  fun testNestedFormGroupControlUsageFromLiteral() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormGroupControlUsageFromArrayLiteral() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormGroupControlUsageFromDeclaration() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormGroupControlUsageFromAttribute() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormGroupGroupUsageFromLiteral() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormGroupGroupUsageFromArrayLiteral() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormGroupGroupUsageFromDeclaration() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormGroupGroupUsageFromAttribute() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormArrayUsageFromLiteral() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormArrayUsageFromArrayLiteral() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormArrayUsageFromDeclaration() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testNestedFormArrayUsageFromAttribute() =
    angular.doUsageHighlightingTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0)

}