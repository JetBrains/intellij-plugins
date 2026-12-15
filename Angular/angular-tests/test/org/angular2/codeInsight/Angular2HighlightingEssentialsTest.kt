// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2ContentRoot
import org.angular2.Angular2TestModule.ANGULAR_CDK_14_2_0
import org.angular2.Angular2TestModule.ANGULAR_COMMON_16_2_8
import org.angular2.Angular2TestModule.ANGULAR_COMMON_17_3_0
import org.angular2.Angular2TestModule.ANGULAR_COMMON_18_2_1
import org.angular2.Angular2TestModule.ANGULAR_COMMON_19_2_0
import org.angular2.Angular2TestModule.ANGULAR_CORE_15_1_5
import org.angular2.Angular2TestModule.ANGULAR_CORE_16_2_8
import org.angular2.Angular2TestModule.ANGULAR_CORE_17_3_0
import org.angular2.Angular2TestModule.ANGULAR_CORE_18_2_1
import org.angular2.Angular2TestModule.ANGULAR_CORE_19_2_0
import org.angular2.Angular2TestModule.ANGULAR_CORE_20_1_4
import org.angular2.Angular2TestModule.ANGULAR_CORE_21_1_3
import org.angular2.Angular2TestModule.ANGULAR_CORE_21_2_0
import org.angular2.Angular2TestModule.ANGULAR_CORE_22_0_8
import org.angular2.Angular2TestModule.ANGULAR_CORE_22_2_2
import org.angular2.Angular2TestModule.ANGULAR_FORMS_16_2_8
import org.angular2.Angular2TestModule.IONIC_ANGULAR_8_4_3
import org.angular2.Angular2TestModule.IONIC_CORE_8_4_3
import org.angular2.Angular2TestModule.NGRX_SIGNALS_20_1_0
import org.angular2.Angular2TestModule.RXJS_7_8_1
import org.angular2.Angular2TsConfigFile
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlin5
import org.angular2.TypeScriptServiceKind.TsKotlin5Ls
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.angular2.codeInsight.inspections.Angular2ExpressionTypesInspectionTest
import org.junit.jupiter.api.Test

/**
 * The essential tests of [Angular2HighlightingTest].
 * The class is [TestServiceKinds.essential], so the aggregator on TeamCity runs it with all kinds.
 */
@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsKotlin5, TsKotlin5Ls, TsGoProxy, essential = true)
class Angular2HighlightingEssentialsTest(serviceKind: TypeScriptServiceKind) : Angular2HighlightingTestBase(serviceKind) {

  @Test
  fun testDeprecated() = checkHighlighting(ANGULAR_CORE_15_1_5, dir = true)

  @Test
  fun testUnknownTagsAttributesInlineTemplate() = checkHighlighting(extension = "ts")

  @Test
  fun testHostDirectives() = checkHighlighting(dir = true)

  @Test
  fun testCdkDirectives() = checkHighlighting(ANGULAR_CDK_14_2_0, dir = true)

  @Test
  fun testIonic8() =
    checkHighlighting(ANGULAR_CORE_19_2_0, IONIC_ANGULAR_8_4_3, IONIC_CORE_8_4_3,
                      configurators = listOf(Angular2TsConfigFile(strictTemplates = true)),
                      configureFileName = "app.component.html", dir = true)

  /**
   * Tests an older version of library
   *
   * @see Angular2ExpressionTypesInspectionTest.testNgrxLetContextGuard
   */
  @Test
  fun testNgrxLetAsContextGuard() = checkHighlighting(ANGULAR_CORE_16_2_8, RXJS_7_8_1, dir = true, extension = "ts", strictTemplates = true)

  @Test
  fun testComplexFormControls() = checkHighlighting(ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8, ANGULAR_FORMS_16_2_8,
                                                    extension = "ts", strictTemplates = true)

  @Test
  fun testSignalsColorsHtml() = checkHighlighting(ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8, dir = true,
                                                  configureFileName = "signalsColors.html", checkSymbolNames = true)

  @Test
  fun testBlockFor() = checkHighlighting(ANGULAR_CORE_17_3_0, extension = "ts")

  @Test
  fun testBlockSwitchExhaustive() = checkHighlighting(ANGULAR_CORE_21_2_0, extension = "ts")

  @Test
  fun testSafeNavigationMigration() = checkHighlighting(ANGULAR_CORE_22_0_8, strictTemplates = true, extension = "ts")

  @Test
  fun testForBlockIterableType() = checkHighlighting(ANGULAR_CORE_17_3_0, ANGULAR_COMMON_17_3_0, RXJS_7_8_1,
                                                     strictTemplates = true, extension = "ts")

  @Test
  fun testLetDeclaration() = checkHighlighting(ANGULAR_CORE_18_2_1, ANGULAR_COMMON_18_2_1, extension = "ts")

  @Test
  fun testModelSignals() = checkHighlighting(ANGULAR_CORE_17_3_0,
                                             strictTemplates = true, extension = "ts")

  @Test
  fun testPipeOverloadWithUndefined() = checkHighlighting(ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8, RXJS_7_8_1,
                                                          dir = true, configureFileName = "apps/app.component.html",
                                                          configurators = listOf())

  @Test
  fun testHostBindingsSyntax() =
    checkHighlighting(ANGULAR_CORE_18_2_1, ANGULAR_COMMON_18_2_1, extension = "ts", checkSymbolNames = true)

  @Test
  fun testStandalonePseudoModules() = checkHighlighting(configureFileName = "check.ts", dir = true)

  @Test
  fun testTsconfigPriority() =
    checkHighlighting(ANGULAR_CORE_17_3_0, extension = "html", dir = true, configureFileName = "src/component.html",
                      configurators = listOf())

  @Test
  fun testCrLfComponentFile() =
    angular.doConfiguredTest(ANGULAR_CORE_17_3_0, ANGULAR_COMMON_17_3_0, extension = "ts", configurators = listOf(Angular2TsConfigFile())) {
      checkHighlightingWithCrLfEnsured()
    }

  @Test
  fun testArrowFunctions() =
    checkHighlighting(ANGULAR_CORE_21_2_0, extension = "ts")

  @Test
  fun testDeprecatedInline() = checkHighlighting(checkInjections = true, extension = "ts")

  @Test
  fun testNoRequiredBindingsWithoutModuleScope() =
    checkHighlighting(ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8, ANGULAR_FORMS_16_2_8)

  @Test
  fun testSubjectGenericInference() = checkHighlighting(ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8, RXJS_7_8_1,
                                                        extension = "ts", strictTemplates = true)

  @Test
  fun testBlockDefer() = checkHighlighting(ANGULAR_CORE_17_3_0, extension = "ts")

  @Test
  fun testNgIfOverObjectWithGenericArguments() = checkHighlighting(ANGULAR_FORMS_16_2_8, ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8,
                                                                   extension = "ts")

  @Test
  fun testTemplateBindingsNgFor() =
    checkHighlighting(ANGULAR_CORE_18_2_1, ANGULAR_COMMON_18_2_1, extension = "ts")

  @Test
  fun testViewChildrenSignal() =
    checkHighlighting(ANGULAR_CORE_18_2_1, ANGULAR_COMMON_18_2_1, dir = true)

  @Test
  fun testSignalStore() =
    checkHighlighting(ANGULAR_CORE_20_1_4, NGRX_SIGNALS_20_1_0, extension = "ts",
                      checkSymbolNames = true)

  @Test
  fun testInjectedServicePropertyUsage() =
    checkHighlighting(ANGULAR_CORE_22_2_2, dir = true, configureFileName = "my.service.ts", strictTemplates = true)

  @Test
  fun testNodeModulesOutsideContentRoot() =
    checkHighlighting(ANGULAR_CORE_21_1_3, ANGULAR_COMMON_19_2_0, dir = true,
                      configureFileName = "projects/test1/src/app/app.html",
                      configurators = listOf(Angular2ContentRoot("projects/test1")))

}
