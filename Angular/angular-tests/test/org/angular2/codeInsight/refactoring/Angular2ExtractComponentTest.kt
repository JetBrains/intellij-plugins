// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.refactoring

import com.intellij.refactoring.util.CommonRefactoringUtil.RefactoringErrorHintException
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
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2ExtractComponentTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("refactoring/extractComponent", serviceKind)

  // TODO WEB-67260 - fails on server
  fun _testSingleElementMultiLineFromCaret() {
    doMultiFileTest()
  }

  @Test
  fun testSingleElementSingleLine() {
    doMultiFileTest()
  }

  // TODO WEB-67260 - fails on server
  fun _testMultiElement() {
    doMultiFileTest()
  }

  @Test
  fun testNoElement() {
    doMultiFileTest()
  }

  @Test
  fun testNameClashes() {
    doMultiFileTest()
  }

  @Test
  fun testExtractFromInlineTemplate() {
    doMultiFileTest("src/app/app.component.ts")
  }

  @Test
  fun testUnsupportedSelection() {
    doFailedTest()
  }

  @Test
  fun testUnsupportedSelection2() {
    doFailedTest()
  }

  @Test
  fun testUnsupportedSelection3() {
    doFailedTest()
  }

  @Test
  fun testUnsupportedSelection4() {
    doFailedTest()
  }

  private fun doMultiFileTest(source: String = "src/app/app.component.html") {
    angular.doConfiguredTest(Angular2TestModule.TS_LIB,
                     Angular2TestModule.ANGULAR_CORE_16_2_8,
                     Angular2TestModule.ANGULAR_COMMON_16_2_8,
                     Angular2TestModule.ANGULAR_FORMS_16_2_8,
                     dir = true, checkResult = true, configureFileName = source,
                     configurators = listOf(Angular2TsConfigFile(strictTemplates = true))) {
      performEditorAction("Angular2ExtractComponentAction")
    }
  }

  private fun doFailedTest() {
    assertThrows(RefactoringErrorHintException::class.java) { doMultiFileTest() }
  }

}
