// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.navigation

import com.intellij.ide.util.gotoByName.GotoSymbolModel2
import com.intellij.javascript.testFramework.web.WebFrameworkTestModule
import com.intellij.navigation.NavigationItem
import com.intellij.polySymbols.testFramework.checkListByFile
import com.intellij.testFramework.TestIndexingModeSupporter.IndexingMode
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.TypeScriptServiceKind
import org.angular2.angular2Fixture
import org.angular2.selectedServiceKinds
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

@TestApplication
@ParameterizedClass(name = "ServiceKind={0}, IndexingMode={1}")
@MethodSource("data")
class Angular2GotoSymbolTest(
  serviceKind: TypeScriptServiceKind,
  private val indexingMode: IndexingMode,
) {

  companion object {
    @JvmStatic
    fun data(): List<Arguments> =
      selectedServiceKinds(listOf(TypeScriptServiceKind.None, TypeScriptServiceKind.TsKotlin, TypeScriptServiceKind.TsKotlinLs,
                                  TypeScriptServiceKind.TsGoProxy)).flatMap { serviceKind ->
        listOf(IndexingMode.SMART, IndexingMode.DUMB_FULL_INDEX).map { indexingMode ->
          Arguments.of(serviceKind, indexingMode)
        }
      }
  }

  private val angular: Angular2Fixture by angular2Fixture("navigation/symbol/", serviceKind)

  private fun checkGotoSymbol(name: String, vararg modules: WebFrameworkTestModule, detailed: Boolean = true) {
    angular.doConfiguredTest(*modules) {
      indexingMode.setUpTest(project, testRootDisposable)
      val model = GotoSymbolModel2(project, testRootDisposable)
      assertThat(model.getNames(false)).contains(name)
      val actual = LinkedHashSet<String>()
      for (o in model.getElementsByName(name, false, "")) {
        if (o is NavigationItem) {
          val presentation = o.getPresentation()
          assertNotNull(presentation)
          actual.add(presentation!!.getPresentableText() + " " + presentation.locationString +
                     if (detailed) " - $o" else "")
        }
      }
      checkListByFile(actual.toList(), "${angular.testName}.goto-list.txt", false)
    }
  }

  @Test
  fun testElementSelector() = checkGotoSymbol("app-my-table")

  @Test
  fun testAttributeSelector() = checkGotoSymbol("app-my-table")

  @Test
  fun testAttrAndElementSelector() = checkGotoSymbol("app-my-table")

  @Test
  fun testPipe() = checkGotoSymbol("foo", detailed = false)
}
