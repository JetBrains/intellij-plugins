// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.tsc

import com.intellij.javascript.types.TSType
import com.intellij.lang.javascript.psi.JSCallExpression
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.JSVariable
import com.intellij.lang.typescript.compiler.TypeScriptServiceHolder
import com.intellij.lang.typescript.compiler.languageService.protocol.commands.TypeScriptTypeRequestKind
import com.intellij.lang.typescript.tsc.TypeScriptCompilerEvaluationFacade
import com.intellij.lang.typescript.tsc.TypeScriptServiceGetElementTypeTestCase
import com.intellij.lang.typescript.tsc.TypeScriptServiceTestMixin
import com.intellij.platform.lsp.testFramework.awaitFileOpenedByLspServer
import com.intellij.psi.PsiElement
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.runInEdtAndWait
import org.jetbrains.vuejs.lang.VueTestModule
import org.jetbrains.vuejs.lang.configureVueDependencies
import org.jetbrains.vuejs.lang.typescript.service.VueLanguageToolsVersion
import org.jetbrains.vuejs.lang.typescript.service.VueServiceRuntime
import org.jetbrains.vuejs.lang.typescript.service.plugin.VuePluginTypeScriptService
import org.jetbrains.vuejs.types.VueUnwrapRefType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class VueTypeScriptServiceGetElementTypeTest :
  TypeScriptServiceGetElementTypeTestCase() {

  override fun setUpTypeScriptService() {
    runInEdtAndWait { myFixture.configureVueDependencies(VueTestModule.VUE_3_5_0) }
    TypeScriptServiceTestMixin.setUpTypeScriptService(myFixture) {
      it is VuePluginTypeScriptService
      && it.runtime == VueServiceRuntime(VueLanguageToolsVersion.DEFAULT)
    }
  }

  override fun waitForLspServerToOpenFile() {
    val virtualFile = inReadAction { file.virtualFile }
    timeoutRunBlocking { awaitFileOpenedByLspServer(project, virtualFile) }
  }

  override fun calculateType(element: PsiElement, typeRequestKind: TypeScriptTypeRequestKind): JSType? {
    return super.calculateType(element, typeRequestKind).also {
      assertServiceIsVuePlugin()
    }
  }

  override fun calculateTSType(element: PsiElement, typeRequestKind: TypeScriptTypeRequestKind): TSType? {
    return super.calculateTSType(element, typeRequestKind).also {
      assertServiceIsVuePlugin()
    }
  }

  private fun assertServiceIsVuePlugin() {
    inReadAction {
      assertInstanceOf(VuePluginTypeScriptService::class.java, TypeScriptServiceHolder.getForFile(project, file.virtualFile))
    }
  }

  /**
   * @see [testInstantiateMappedType]
   */
  @Test
  fun testInstantiateMappedTypeVue() {
    // language=vue
    val code = """
    <script setup lang="ts">
    type UnwrapRef<T> = T extends object ? { [P in keyof T]: UnwrapRef<T[P]>; } : T;
    declare function unwrap<T>(value: T): UnwrapRef<T>;
    const unwrapped = unwrap({foo: 123, bar: 456})
    unwrapp<caret>ed
    </script>
    """.trimIndent()
    configureByText("App.vue", code)
    doTestInstantiateMappedType()
  }

  /**
   * @see [testGetResolvedSignature]
   */
  // WEB-80163
  @Test
  fun testGetResolvedSignatureVue() {
    // language=vue
    val code = """
    <script setup lang="ts">
    interface Foo{
        bar(p:string): void;
        bar(p:number): void;
        bar(p:any): void;
    }
    function baz(foo:Foo) {
        foo.bar(1);
    }
    </script>
    """.trimIndent()
    configureByText("App.vue", code)

    waitForServiceInitialized()
    val element = findElement("foo.bar(1)", JSCallExpression::class)
    val resolvedSignature = inReadAction(element) {
      TypeScriptCompilerEvaluationFacade.getResolvedSignature(element)
    }

    inReadAction { assertEquals("bar(p:number): void", resolvedSignature?.text) }
  }

  // WEB-68084
  @Test
  fun testUnwrapRefType() {
    // language=vue
    val code = """
    <script setup lang="ts">
    const a:number = 42
    </script>
    """.trimIndent()
    configureByText("App.vue", code)
    val element = findElement("a:number = 42", JSVariable::class)
    val jsType = calculateType(element)
    assertNotNull(jsType)
    assertPresentableTypeText("number", element) { VueUnwrapRefType(jsType!!, element).substitute() }
  }
}
