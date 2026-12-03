// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.testFramework.fixtures.EditorHintFixture
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule.ANGULAR_COMMON_18_2_1
import org.angular2.Angular2TestModule.ANGULAR_CORE_18_2_1
import org.angular2.Angular2TestModule.ANGULAR_CORE_19_2_0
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
class Angular2ParameterInfoTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("parameterInfo", serviceKind)
  private lateinit var myHintFixture: EditorHintFixture

  @BeforeEach
  fun setUp() {
    myHintFixture = EditorHintFixture(angular.testRootDisposable)
  }

  @Test
  fun testPipe() =
    angular.doParameterInfoTest(extension = "ts",
                        configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testTemplateBindingsNgIfEmpty() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, ANGULAR_COMMON_18_2_1,
                        extension = "ts",
                        configurators = listOf(Angular2TsConfigFile(strictNullChecks = false)))

  @Test
  fun testTemplateBindingsNgIf1() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, ANGULAR_COMMON_18_2_1,
                        extension = "ts",
                        configurators = listOf(Angular2TsConfigFile(strictNullChecks = false)))

  @Test
  fun testTemplateBindingsNgIf2() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, ANGULAR_COMMON_18_2_1,
                        extension = "ts",
                        configurators = listOf(Angular2TsConfigFile(strictNullChecks = false)))

  @Test
  fun testTemplateBindingsNgIf3() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, ANGULAR_COMMON_18_2_1,
                        extension = "ts",
                        configurators = listOf(Angular2TsConfigFile(strictNullChecks = false)))

  @Test
  fun testForBlock1() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, extension = "html")

  @Test
  fun testForBlock2() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, extension = "html")

  @Test
  fun testForBlock3() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, extension = "html")

  @Test
  fun testIfBlock1() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, extension = "html")

  @Test
  fun testIfBlock2() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, extension = "html")

  @Test
  fun testIfBlock3() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, extension = "html")

  @Test
  fun testIfBlock4() =
    angular.doParameterInfoTest(ANGULAR_CORE_18_2_1, extension = "html")

  @Test
  fun testDeferBlock1() =
    angular.doParameterInfoTest(ANGULAR_CORE_19_2_0, extension = "html")

  @Test
  fun testDeferBlock2() =
    angular.doParameterInfoTest(ANGULAR_CORE_19_2_0, extension = "html")

  @Test
  fun testDeferBlock3() =
    angular.doParameterInfoTest(ANGULAR_CORE_19_2_0, extension = "html")

  @Test
  fun testDeferBlock4() =
    angular.doParameterInfoTest(ANGULAR_CORE_19_2_0, extension = "html")

}
