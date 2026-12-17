// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.inspections

import com.intellij.codeHighlighting.HighlightDisplayLevel
import com.intellij.codeInsight.daemon.impl.analysis.HtmlUnknownTargetInspection
import com.intellij.htmltools.codeInspection.htmlInspections.HtmlFormInputWithoutLabelInspection
import com.intellij.lang.javascript.JSTestUtils
import com.intellij.lang.javascript.inspections.JSDuplicatedDeclarationInspection
import com.intellij.lang.javascript.inspections.JSMethodCanBeStaticInspection
import com.intellij.lang.javascript.inspections.JSUnusedGlobalSymbolsInspection
import com.intellij.lang.javascript.inspections.JSUnusedLocalSymbolsInspection
import com.intellij.lang.javascript.inspections.UnterminatedStatementJSInspection
import com.intellij.lang.typescript.inspections.TypeScriptUnresolvedReferenceInspection
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.Angular2TsConfigFile
import org.angular2.SkipTsGoProxy
import org.angular2.SkipTsKotlin
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlin5
import org.angular2.TypeScriptServiceKind.TsKotlin5Ls
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.angular2.inspections.AngularConstantReassignmentInspection
import org.angular2.inspections.AngularInaccessibleSymbolInspection
import org.angular2.inspections.AngularUncalledSignalLengthPropertyAccessInspection
import org.angular2.lang.Angular2Bundle
import org.junit.jupiter.api.Test

/**
 * @see Angular2DecoratorInspectionsTest
 * @see Angular2TemplateInspectionsTest
 */
@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsKotlin5, TsKotlin5Ls, TsGoProxy)
class Angular2TsInspectionsTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("inspections/ts", serviceKind)

  @Test
  fun testUnusedSymbol() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       configureFileName = "unused.ts",
                       dir = true,
                       inspections = listOf(JSUnusedGlobalSymbolsInspection::class.java,
                                            JSUnusedLocalSymbolsInspection::class.java))

  @Test
  fun testUnusedSymbolNg17() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_CORE_17_3_0,
                       configureFileName = "unused.ts",
                       dir = true,
                       inspections = listOf(JSUnusedGlobalSymbolsInspection::class.java,
                                            JSUnusedLocalSymbolsInspection::class.java))

  @Test
  fun testUnusedSetter() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       dir = true,
                       inspections = listOf(JSUnusedGlobalSymbolsInspection::class.java,
                                            JSUnusedLocalSymbolsInspection::class.java))

  @Test
  fun testMethodCanBeStatic() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8, dir = true) {
      val canBeStaticInspection = JSMethodCanBeStaticInspection()
      JSTestUtils.setInspectionHighlightLevel(project, canBeStaticInspection, HighlightDisplayLevel.WARNING, testRootDisposable)
      enableInspections(canBeStaticInspection)
    }

  @Test
  fun testInaccessibleSymbolPrivateAllowed() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_CORE_22_2_2, Angular2TestModule.TS_LIB,
                       configurators = listOf(Angular2TsConfigFile()),
                       inspections = listOf(AngularInaccessibleSymbolInspection::class.java))

  @Test
  fun testUnterminated() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       inspections = listOf(UnterminatedStatementJSInspection::class.java))

  @Test
  fun testUnusedReference() =
    angular.doConfiguredTest(dir = true, checkResult = true, extension = "html") {
      enableInspections(JSUnusedGlobalSymbolsInspection::class.java,
                        JSUnusedLocalSymbolsInspection::class.java)
      checkHighlighting()
      for (attrToRemove in mutableListOf("notUsedRef", "anotherNotUsedRef", "notUsedRefWithAttr", "anotherNotUsedRefWithAttr")) {
        moveToOffsetBySignature("<caret>$attrToRemove")
        launchAction(
          try {
            findSingleIntention("Remove unused variable '$attrToRemove'")
          }
          catch (e: AssertionError) {
            findSingleIntention("Remove unused constant '$attrToRemove'")
          })
      }
    }

  @Test
  fun testId() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       inspections = listOf(JSUnusedGlobalSymbolsInspection::class.java,
                                            JSUnusedLocalSymbolsInspection::class.java))

  @Test
  fun testPipeAndArgResolution() =
    angular.doHighlightingTest(inspections = listOf(TypeScriptUnresolvedReferenceInspection::class.java),
                       dir = true,
                       extension = "html")

  @Test
  fun testHtmlTargetWithInterpolation() =
    angular.doHighlightingTest(inspections = listOf(HtmlUnknownTargetInspection::class.java),
                       extension = "html")

  @Test
  fun testDuplicateDeclarationOff() =
    angular.doHighlightingTest(inspections = listOf(JSDuplicatedDeclarationInspection::class.java),
                       dir = true,
                       extension = "html")

  @Test
  fun testDuplicateDeclarationOffTemplate() =
    angular.doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       inspections = listOf(JSDuplicatedDeclarationInspection::class.java))

  @Test
  fun testEmptyVarDefinition() =
    angular.doHighlightingTest(inspections = listOf(JSUnusedLocalSymbolsInspection::class.java),
                       extension = "html")

  @Test
  fun testMissingLabelSuppressed() =
    angular.doHighlightingTest(inspections = listOf(HtmlFormInputWithoutLabelInspection::class.java),
                       dir = true,
                       extension = "html")

  @Test
  fun testUncalledSignalLengthPropertyAccess() =
    angular.checkHighlightingAndQuickFix(
      Angular2TestModule.ANGULAR_CORE_20_1_4,
      inspections = listOf(AngularUncalledSignalLengthPropertyAccessInspection::class.java),
      quickFixName = Angular2Bundle.message("angular.inspection.uncalled-signal-length-property-access.quick-fix.message")
    )

  /**
   * The stub of `@angular/core` declares no `WritableSignal`, so the symbol does not resolve.
   * A local type with the `SIGNAL` brand and the `set` and `update` methods is then a `WritableSignal`.
   * A local `Signal` without these methods keeps the error.
   */
  @Test
  fun testTwoWayBindingToReadonlySignalWithoutWritableSignalSymbol() =
    angular.doHighlightingTest(inspections = listOf(AngularConstantReassignmentInspection::class.java),
                               dir = true,
                               configureFileName = "app.component.ts")

}
