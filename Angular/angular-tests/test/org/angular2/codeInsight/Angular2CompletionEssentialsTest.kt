// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.ANGULAR_CORE_19_2_0
import org.angular2.Angular2TestModule.ANGULAR_CORE_21_2_0
import org.angular2.Angular2TsConfigFile
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlin5
import org.angular2.TypeScriptServiceKind.TsKotlin5Ls
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.junit.jupiter.api.Test

/**
 * The essential tests of [Angular2CompletionTest].
 * The class is [TestServiceKinds.essential], so the aggregator on TeamCity runs it with all kinds.
 */
@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsKotlin5, TsKotlin5Ls, TsGoProxy, essential = true)
class Angular2CompletionEssentialsTest(serviceKind: TypeScriptServiceKind) : Angular2CompletionTestBase(serviceKind) {

  @Test
  fun testExportAs() =
    angular.doLookupTest(checkDocumentation = true)

  @Test
  fun testHostDirectiveInputMapping() =
    angular.doLookupTest(renderTypeText = true, renderPriority = false)

  @Test
  fun testSignal() =
    doBasicCompletionTest(Angular2TestModule.ANGULAR_CORE_16_2_8)

  @Test
  fun testTemplatesCompletion16Strict() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_16_2_8, Angular2TestModule.ANGULAR_COMMON_16_2_8,
                 extension = "html", configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testPrimaryBlocks() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "html")

  @Test
  fun testIfBlock() =
    doTypingTest("if\n", Angular2TestModule.ANGULAR_CORE_17_3_0)

  @Test
  fun testIfBlockParameters() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "html", checkDocumentation = true)

  @Test
  fun testForBlockImplicitVariableInExpr() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "html", checkDocumentation = true,
                 lookupItemFilter = { it.lookupString == "\$count" })

  @Test
  fun testForBlockVariablesInExpr() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "html",
                 lookupItemFilter = { it.priority >= 100 })

  @Test
  fun testDeferBlockOnTriggers() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "html")

  @Test
  fun testKeyofAttribute() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testLetBlockExpression() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_18_2_1, extension = "html") {
      it.priority >= 100
    }

  @Test
  fun testHostBindingDecorator1() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "ts")

  @Test
  fun testObjectInitializerProperties() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "ts",
                 locations = listOf("[product]=\"{<caret>}\"", "[product]=\"{title,<caret>}\""))

  @Test
  fun testViewChildrenSignal() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "ts",
                 locations = (1..6).map { "\"<caret>area$it\"" })

  @Test
  fun testSignalStore() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_20_1_4, Angular2TestModule.NGRX_SIGNALS_20_1_0, extension = "ts",
                 configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testTemplateBindingsNgFor() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_CORE_17_3_0, Angular2TestModule.ANGULAR_COMMON_17_3_0, extension = "ts",
                 lookupItemFilter = { it.priority > 0 && it.lookupString != "Component" },
                 locations = listOf(
                   "<div *ngFor=\"<caret>let foo of [1,2,3]; trackBy: trackByFn; let index = index\"></div>",
                   "<div *ngFor=\"let <caret>foo of [1,2,3]; trackBy: trackByFn; let index = index\"></div>",
                   "<div *ngFor=\"let foo <caret>of [1,2,3]; trackBy: trackByFn; let index = index\"></div>",
                   "<div *ngFor=\"let foo of <caret>[1,2,3]; trackBy: trackByFn; let index = index\"></div>",
                   "<div *ngFor=\"let foo of [1,2,3]; <caret>trackBy: trackByFn; let index = index\"></div>",
                   "<div *ngFor=\"let foo of [1,2,3]; trackBy: <caret>trackByFn; let index = index\"></div>",
                   "<div *ngFor=\"let foo of [1,2,3]; trackBy: trackByFn; <caret>let index = index\"></div>",
                   "<div *ngFor=\"let foo of [1,2,3]; trackBy: trackByFn; let <caret>index = index\"></div>",
                   "<div *ngFor=\"let foo of [1,2,3]; trackBy: trackByFn; let index = <caret>index\"></div>",
                 ))

  @Test
  fun testNarrowingInCaseBlock() =
    angular.doLookupTest(ANGULAR_CORE_19_2_0, extension = "html", dir = true, configurators = listOf(Angular2TsConfigFile())) {
      it.priority > 0.0
    }

  @Test
  fun testAutoImportWithDFilesNg20_1() =
    angular.doEditorTypingTest(Angular2TestModule.ANGULAR_CORE_20_1_4, configureFileName = "autoImportWithDFiles.ts", checkResult = true) {
      completeBasic()
      type("SetFn\n")
    }

  @Test
  fun testComponentLifecycleHooks() =
    angular.doLookupTest(ANGULAR_CORE_21_2_0, renderTailText = true)

}
