package org.angular2.codeInsight

import com.intellij.lang.typescript.service.configureJSInlayHints
import com.intellij.lang.typescript.service.testTSServiceInlayHints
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
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2ServiceInlayHintsTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("inlayHints", serviceKind)

  @Test
  fun testBasic() = angular.doConfiguredTest(
    Angular2TestModule.ANGULAR_CORE_18_2_1, Angular2TestModule.ANGULAR_COMMON_18_2_1,
    configurators = listOf(Angular2TsConfigFile())
  ) {
    testTSServiceInlayHints()
  }

  @Test
  fun testExternalTemplate() = angular.doConfiguredTest(
    Angular2TestModule.ANGULAR_CORE_18_2_1, Angular2TestModule.ANGULAR_COMMON_18_2_1,
    dir = true,
    extension = "html",
    configurators = listOf(Angular2TsConfigFile())
  ) {
    testTSServiceInlayHints()
  }

  @Test
  fun testPipeExternalTemplate() = angular.doConfiguredTest(
    Angular2TestModule.ANGULAR_CORE_18_2_1, Angular2TestModule.ANGULAR_COMMON_18_2_1,
    dir = true,
    extension = "html",
    configurators = listOf(Angular2TsConfigFile())
  ) {
    testTSServiceInlayHints()
  }

  @Test
  fun testPipe() = angular.doConfiguredTest(
    Angular2TestModule.ANGULAR_CORE_18_2_1, Angular2TestModule.ANGULAR_COMMON_18_2_1,
    configurators = listOf(Angular2TsConfigFile())
  ) {
    testTSServiceInlayHints()
  }

  @Test
  fun testAnyCalls() = angular.doConfiguredTest(
    Angular2TestModule.ANGULAR_CORE_18_2_1, Angular2TestModule.ANGULAR_COMMON_18_2_1,
    configurators = listOf(Angular2TsConfigFile())
  ) {
    testTSServiceInlayHints()
  }

  @Test
  fun testExternalTemplateNoComponent() = angular.doConfiguredTest(
    Angular2TestModule.ANGULAR_CORE_20_1_4,
    dir = false,
    extension = "html",
  ) {
    testTSServiceInlayHints()
  }

  @BeforeEach
  fun setUp() {
    angular.fixture.configureJSInlayHints(
      showForShortHandFunctionsOnlyParamTypes = true,
      showForFunctionReturnTypes = true,
      showForParamTypes = true,
      showForLiteralParamNames = true,
      showForNonLiteralParamNames = true,
      showForVariablesAndFieldsTypes = true,
    )
  }
}