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
import org.angular2.Angular2TestCase
import org.angular2.Angular2TestModule
import org.angular2.Angular2TsConfigFile
import org.angular2.SkipTsGoProxy
import org.angular2.SkipTsKotlin
import org.angular2.TestNoService
import org.angular2.TestTsGoProxy
import org.angular2.TestTsKotlin
import org.angular2.TestTsKotlin5
import org.angular2.TestTsKotlin5Ls
import org.angular2.TestTsKotlinLs
import org.angular2.inspections.AngularInaccessibleSymbolInspection
import org.angular2.inspections.AngularUncalledSignalLengthPropertyAccessInspection
import org.angular2.lang.Angular2Bundle
import org.junit.Test

/**
 * @see Angular2DecoratorInspectionsTest
 * @see Angular2TemplateInspectionsTest
 */
@TestNoService
@TestTsGoProxy
@TestTsKotlin
@TestTsKotlinLs
@TestTsKotlin5Ls
@TestTsKotlin5
class Angular2TsInspectionsTest : Angular2TestCase("inspections/ts") {

  @Test
  fun testUnusedSymbol() =
    doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       configureFileName = "unused.ts",
                       dir = true,
                       inspections = listOf(JSUnusedGlobalSymbolsInspection::class.java,
                                            JSUnusedLocalSymbolsInspection::class.java))

  @Test
  fun testUnusedSymbolNg17() =
    doHighlightingTest(Angular2TestModule.ANGULAR_CORE_17_3_0,
                       configureFileName = "unused.ts",
                       dir = true,
                       inspections = listOf(JSUnusedGlobalSymbolsInspection::class.java,
                                            JSUnusedLocalSymbolsInspection::class.java))

  @Test
  fun testUnusedSetter() =
    doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       dir = true,
                       inspections = listOf(JSUnusedGlobalSymbolsInspection::class.java,
                                            JSUnusedLocalSymbolsInspection::class.java))

  @Test
  fun testMethodCanBeStatic() =
    doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8, dir = true) {
      val canBeStaticInspection = JSMethodCanBeStaticInspection()
      JSTestUtils.setInspectionHighlightLevel(project, canBeStaticInspection, HighlightDisplayLevel.WARNING, testRootDisposable)
      enableInspections(canBeStaticInspection)
    }

  @Test
  fun testInaccessibleSymbolPrivateAllowed() =
    doHighlightingTest(Angular2TestModule.ANGULAR_CORE_22_2_2, Angular2TestModule.TS_LIB,
                       configurators = listOf(Angular2TsConfigFile()),
                       inspections = listOf(AngularInaccessibleSymbolInspection::class.java))

  @Test
  fun testUnterminated() =
    doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       inspections = listOf(UnterminatedStatementJSInspection::class.java))

  @Test
  fun testUnusedReference() =
    doConfiguredTest(dir = true, checkResult = true, extension = "html") {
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
    doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       inspections = listOf(JSUnusedGlobalSymbolsInspection::class.java,
                                            JSUnusedLocalSymbolsInspection::class.java))

  @Test
  fun testPipeAndArgResolution() =
    doHighlightingTest(inspections = listOf(TypeScriptUnresolvedReferenceInspection::class.java),
                       dir = true,
                       extension = "html")

  @Test
  fun testHtmlTargetWithInterpolation() =
    doHighlightingTest(inspections = listOf(HtmlUnknownTargetInspection::class.java),
                       extension = "html")

  @Test
  fun testDuplicateDeclarationOff() =
    doHighlightingTest(inspections = listOf(JSDuplicatedDeclarationInspection::class.java),
                       dir = true,
                       extension = "html")

  @Test
  fun testDuplicateDeclarationOffTemplate() =
    doHighlightingTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                       inspections = listOf(JSDuplicatedDeclarationInspection::class.java))

  @Test
  fun testEmptyVarDefinition() =
    doHighlightingTest(inspections = listOf(JSUnusedLocalSymbolsInspection::class.java),
                       extension = "html")

  @Test
  fun testMissingLabelSuppressed() =
    doHighlightingTest(inspections = listOf(HtmlFormInputWithoutLabelInspection::class.java),
                       dir = true,
                       extension = "html")

  @Test
  fun testUncalledSignalLengthPropertyAccess() =
    checkHighlightingAndQuickFix(
      Angular2TestModule.ANGULAR_CORE_20_1_4,
      inspections = listOf(AngularUncalledSignalLengthPropertyAccessInspection::class.java),
      quickFixName = Angular2Bundle.message("angular.inspection.uncalled-signal-length-property-access.quick-fix.message")
    )

}
