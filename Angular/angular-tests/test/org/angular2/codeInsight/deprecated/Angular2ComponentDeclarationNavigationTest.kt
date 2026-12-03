// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.codeInsight.navigation.actions.GotoDeclarationAction
import com.intellij.codeInsight.navigation.actions.GotoTypeDeclarationAction
import com.intellij.model.Symbol
import com.intellij.model.psi.PsiSymbolService
import com.intellij.model.psi.impl.targetSymbols
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TestUtil
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource

@Deprecated("Use test appropriate for IDE feature being tested - e.g. go to declaration")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
@ParameterizedClass(name = "Component={0}, Injected={1}: {2}, {3}")
@MethodSource("data")
class Angular2ComponentDeclarationNavigationTest(
  private val myIsComponent: Boolean,
  private val muIsInjected: Boolean,
  private val myLocation: String,
  private val myElementText: String?,
) {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = Angular2TestUtil.getBaseTestDataPath() + "deprecated/component-navigation"
  }

  @Test
  fun testGoToDeclarationHandler(): Unit = timeoutRunBlocking {
    doTest(GotoDeclarationAction(),
           if (muIsInjected) "customUsage.ts" else "customUsage.html",
           myLocation,
           if (myIsComponent) "Component Declaration" else "Directive Declaration",
           "custom.ts",
           myElementText)
  }

  @Test
  fun testTypeDeclarationHandler(): Unit = timeoutRunBlocking {
    if (myIsComponent) {
      doTest(GotoTypeDeclarationAction(),
             if (muIsInjected) "customUsage.ts" else "customUsage.html",
             myLocation,
             "Component Template",
             "custom.html",
             "<div>custom</div>")
    }
    else {
      doTest(GotoTypeDeclarationAction(),
             if (muIsInjected) "customUsage.ts" else "customUsage.html",
             myLocation,
             null,
             if (muIsInjected) "customUsage.ts" else "customUsage.html",
             null)
    }
  }

  private fun doTest(
    action: AnAction,
    testFile: String,
    location: String,
    actionLabel: String?,
    targetFile: String?,
    elementText: String?,
  ): Unit = timeoutRunBlocking {
    myFixture.configureByFiles(testFile, "custom.html", "custom.ts", "package.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature(location) }
    val (result, focusedEditor) = withContext(Dispatchers.EDT) {
      myFixture.testAction(action) to FileEditorManager.getInstance(myFixture.getProject()).selectedTextEditor
    }
    assertEquals(actionLabel, result.text)
    val file = readAction { PsiDocumentManager.getInstance(myFixture.getProject()).getPsiFile(focusedEditor!!.getDocument()) }
    assertEquals(targetFile, file!!.getName())
    if (elementText == null) {
      return@timeoutRunBlocking
    }
    val symbols: Collection<Symbol?> = readAction { targetSymbols(file, focusedEditor!!.getCaretModel().offset) }
    assertThat(symbols).hasSize(1)
    val symbol = symbols.firstOrNull()
    if (symbol is PolySymbol) {
      assertThat(symbol).isInstanceOf(PolySymbol::class.java)
      assertEquals(elementText, symbol.name)
    }
    else {
      val psiElement = readAction { PsiSymbolService.getInstance().extractElementFromSymbol(symbol!!) }
      assertNotNull(psiElement, "Bad symbol class: " + symbol!!.javaClass)
      assertEquals(elementText, readAction { psiElement!!.getText() })
    }
  }

  companion object {
    @JvmStatic
    fun data(): Collection<Array<Any>> {
      return listOf(arrayOf<Any>(true, false, "<my-cu<caret>st", "my-customer"),
                    arrayOf<Any>(true, true, "<my-cu<caret>st", "my-customer"),
                    arrayOf<Any>(true, false, "my-cu<caret>stomer-att", "my-customer-attr"),
                    arrayOf<Any>(true, true, "my-cu<caret>stomer-att", "my-customer-attr"),
                    arrayOf<Any>(false, false, "foo-<caret>dir", "foo-directive"),
                    arrayOf<Any>(false, true, "foo-<caret>dir", "foo-directive"))
    }
  }
}
