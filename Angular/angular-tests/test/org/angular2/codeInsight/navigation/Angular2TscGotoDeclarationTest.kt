// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.navigation

import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.lang.typescript.getNavigationFromService
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.progress.runBlockingMaybeCancellable
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule.ANGULAR_CORE_20_1_4
import org.angular2.Angular2TestModule.NGRX_SIGNALS_20_1_0
import org.angular2.Angular2TsConfigFile
import org.angular2.SkipTsGoProxy
import org.angular2.SkipTsKotlin
import org.angular2.SkipTsNode
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2TscGotoDeclarationTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("navigation/declaration", serviceKind)

  @Test
  fun testSignalStore() = angular.doGotoDeclarationTest("<caret>books: Book[];",
                                                ANGULAR_CORE_20_1_4, NGRX_SIGNALS_20_1_0,
                                                configurators = listOf(Angular2TsConfigFile()))

  /** Only the TSKotlin language service gives the navigation for an element of a template. */
  @Test
  @SkipTsNode
  @SkipTsGoProxy
  @SkipTsKotlin
  fun testLetDeclarationFromService() = angular.doConfiguredTest(ANGULAR_CORE_20_1_4, configurators = listOf(Angular2TsConfigFile())) {
    val injectedLanguageManager = InjectedLanguageManager.getInstance(project)
    val (hostEditor, reference, expected) = runReadActionBlocking {
      val hostEditor = InjectedLanguageEditorUtil.getTopLevelEditor(editor)
      val reference = injectedLanguageManager.findInjectedElementAt(injectedLanguageManager.getTopLevelFile(file), hostEditor.caretModel.offset)!!
      Triple(hostEditor, reference, (reference.parent as JSReferenceExpression).resolve()!!)
    }
    val targets = PlatformTestUtil.callOnBgtSynchronously({ runBlockingMaybeCancellable { readAction { getNavigationFromService(project, reference, hostEditor) } } }, 10)
    assertEquals(runReadActionBlocking { listOf(expected).map(::describe) }, runReadActionBlocking { targets.orEmpty().map(::describe) })
  }

  private fun describe(element: PsiElement): String =
    "${element.javaClass.simpleName} '${element.text}' at ${InjectedLanguageManager.getInstance(element.project).injectedToHost(element, element.textRange)}"

}