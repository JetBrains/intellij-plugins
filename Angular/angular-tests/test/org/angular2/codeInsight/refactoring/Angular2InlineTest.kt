package org.angular2.codeInsight.refactoring

import com.intellij.javascript.testFramework.web.WebFrameworkTestModule
import com.intellij.lang.javascript.refactoring.inline.JSInlineHandler
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.util.NotNullLazyValue
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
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
import org.angular2.refactoring.inline.Angular2InlineHandler
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2InlineTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("refactoring/inline", serviceKind)

  @Test
  fun testLetVariableMulti() =
    doTest(false, Angular2TestModule.ANGULAR_CORE_18_2_1)

  @Test
  fun testLetVariableSingle() =
    doTest(true, Angular2TestModule.ANGULAR_CORE_18_2_1)

  @Test
  fun testLetVariableComplexExpr() =
    doTest(false, Angular2TestModule.ANGULAR_CORE_18_2_1)

  private fun doTest(onlyOneRef: Boolean, vararg modules: WebFrameworkTestModule) =
    angular.doConfiguredTest(*modules, extension = "html", checkResult = true) {
      invokeHandler(onlyOneRef)
    }

  private fun invokeHandler(onlyOneRef: Boolean) {
    val targetElement = angular.fixture.elementAtCaret
    val handler = getInlineHandler(onlyOneRef)
    handler.inlineElement(angular.project, angular.fixture.editor, targetElement)
  }

  private fun getInlineHandler(onlyOneRef: Boolean): JSInlineHandler =
    object : Angular2InlineHandler() {
      override fun getSettingsForElement(
        element: PsiElement,
        editor: Editor,
        invocationReference: PsiReference?,
        elementUsages: NotNullLazyValue<Collection<PsiReference>>,
      ): Settings? {
        val settings = super.getSettingsForElement(element, editor, invocationReference, elementUsages)
        settings?.setOneRefToInline(onlyOneRef)
        return settings
      }
    }
}