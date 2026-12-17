// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.javascript.testFramework.web.configureAndCopyPaste
import com.intellij.javascript.testFramework.web.performCopyPaste
import com.intellij.lang.javascript.editor.JSCopyPasteService
import com.intellij.lang.javascript.pasteAndWaitJSCopyPasteService
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.components.service
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2CopyPasteTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("copyPaste", serviceKind)

  @Test
  fun testBasic() {
    doTest("html", "html")
  }

  @Test
  fun testBasicToInjected() {
    doTest("html", "ts")
  }

  @Test
  fun testInjected() {
    doTest("ts", "ts")
  }

  @Test
  fun testInjectedToBasic() {
    doTest("ts", "html")
  }

  @Test
  fun testExpression() {
    doTest("html", "html")
  }

  @Test
  fun testExpressionCut() {
    angular.doConfiguredTest(Angular2TestModule.ANGULAR_CORE_13_3_5,
                             Angular2TestModule.ANGULAR_COMMON_13_3_5,
                             Angular2TestModule.ANGULAR_CDK_14_2_0,
                             configureFile = false, dir = true, checkResult = true) {
      configureFromTempProjectFile("source.component.html")
      // The copy tasks run after the commit of the cut, so they read the cut text from the snapshot.
      project.service<JSCopyPasteService>().holdCopyProcessing().use {
        performEditorAction("EditorCut")
        PsiDocumentManager.getInstance(project).commitAllDocuments()
      }
      configureFromTempProjectFile("destination.component.html")
      pasteAndWaitJSCopyPasteService()
      WriteAction.runAndWait<Throwable> {
        FileDocumentManager.getInstance().saveAllDocuments()
      }
    }
  }

  @Test
  fun testExpressionFromInjected() {
    doTest("ts", "html")
  }

  @Test
  fun testExpressionToInjected() {
    doTest("html", "ts")
  }

  @Test
  fun testExpressionToHtml() {
    doTest("html", "html")
  }

  @Test
  fun testHtmlToExpression() {
    doTest("html", "html")
  }

  @Test
  fun testNgFor() {
    doTest("html", "html")
  }

  @Test
  fun testSelf() {
    doSameFileTest("html", "</div >\n<caret>")
  }

  @Test
  fun testUndefined() {
    doTest("html", "html")
  }

  @Test
  fun testAliased() {
    doTest("html", "html")
  }

  @Test
  fun testPasteAngularSymbolIntoStringDoesNotAddImport() {
    // WEB-77726
    doTestFiles("source.component.ts", "eslint.config.mjs")
  }

  private fun doSameFileTest(ext: String, pasteSignature: String) {
    angular.doConfiguredTest(Angular2TestModule.ANGULAR_CORE_13_3_5,
                     Angular2TestModule.ANGULAR_COMMON_13_3_5,
                     Angular2TestModule.ANGULAR_CDK_14_2_0,
                     configureFile = true, dir = true,
                     configureFileName = "source.component.$ext", checkResult = true) {
      performCopyPaste(pasteSignature)
    }
  }

  private fun doTest(srcExt: String, destExt: String) {
    doTestFiles("source.component.$srcExt", "destination.component.$destExt")
  }

  private fun doTestFiles(sourceFile: String, destinationFile: String) {
    angular.doConfiguredTest(Angular2TestModule.ANGULAR_CORE_13_3_5,
                     Angular2TestModule.ANGULAR_COMMON_13_3_5,
                     Angular2TestModule.ANGULAR_CDK_14_2_0,
                     configureFile = false, dir = true, checkResult = true) {
      configureAndCopyPaste(sourceFile, destinationFile)
    }
  }

}
