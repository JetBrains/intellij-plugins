// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.lang.javascript.TypeScriptTestUtil
import com.intellij.lang.javascript.psi.JSTypeOwner
import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.lang.javascript.psi.ecma6.TypeScriptFunction
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.polySymbols.testFramework.resolveReference
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2PipesTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/pipes"
  }

  private fun doTestAsyncPipeResolution() {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_8_2_14,
                                    Angular2TestModule.ANGULAR_COMMON_8_2_14,
                                    Angular2TestModule.RXJS_6_4_0)
    myFixture.configureByFiles("asyncPipe.html", "asyncPipe.ts")
    var transformMethod = runReadActionBlocking { myFixture.resolveReference("makeObservable() | as<caret>ync") }
    assertEquals("common.d.ts", runReadActionBlocking { transformMethod.getContainingFile().getName() })
    assertEquals("transform<T>(obj: Observable<T> | null | undefined): T | null;", runReadActionBlocking { transformMethod.getText() })
    transformMethod = runReadActionBlocking { myFixture.resolveReference("makePromise() | as<caret>ync") }
    assertEquals("common.d.ts", runReadActionBlocking { transformMethod.getContainingFile().getName() })
    assertEquals("transform<T>(obj: Promise<T> | null | undefined): T | null;", runReadActionBlocking { transformMethod.getText() })
    val contactField = runReadActionBlocking { myFixture.resolveReference("contact.crea<caret>ted_at") }
    assertEquals("asyncPipe.ts", runReadActionBlocking { contactField.getContainingFile().getName() })
    val contactFieldOptional = runReadActionBlocking { myFixture.resolveReference("(makeObservable() | async)?.leng<caret>th") }
    assertEquals("lib.es5.d.ts", runReadActionBlocking { contactFieldOptional.getContainingFile().getName() })
  }

  @Test
  fun testPipeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("pipe.html", "package.json", "custom.ts")
    myFixture.completeBasic()
    val variants = myFixture.getLookupElementStrings()!!
    assertThat(variants).contains("filta")
  }

  @Test
  fun testPipeResolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("pipeCustom.resolve.html", "package.json", "custom.ts")
    val resolve = readAction { myFixture.resolveReference("fil<caret>ta") }
    assertEquals("custom.ts", runReadActionBlocking { resolve.getContainingFile().getName() })
    assertInstanceOf(TypeScriptFunction::class.java, resolve)
    readAction {
      assertInstanceOf(TypeScriptClass::class.java, resolve.getParent())
      assertEquals("SearchPipe", (resolve.getParent() as TypeScriptClass).getName())
    }
  }

  @Test
  fun testStandardPipesCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_8_2_14)
    myFixture.configureByFiles("pipe.html")
    myFixture.completeBasic()
    val variants = myFixture.getLookupElementStrings()!!
    assertThat(variants).contains("async", "date", "i18nPlural", "i18nSelect", "json", "lowercase", "currency", "number", "percent", "slice", "uppercase", "titlecase", "date")
  }

  @Test
  fun testNormalPipeResultCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_8_2_14)
    myFixture.configureByFiles("pipeResultCompletion.html")
    myFixture.completeBasic()
    val variants = myFixture.getLookupElementStrings()!!
    assertThat(variants).doesNotContain("wait", "wake", "year", "xml", "stack")
    assertThat(variants).contains("big", "anchor", "substr")
  }

  @Test
  fun testGenericClassPipeResultCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_8_2_14)
    myFixture.configureByFiles("genericClassPipe.ts")
    myFixture.completeBasic()
    val variants = myFixture.getLookupElementStrings()!!
    assertThat(variants).contains("bark", "eat")
  }

  @Test
  fun testAsyncPipeResultCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_8_2_14, Angular2TestModule.RXJS_6_4_0)
    myFixture.configureByFiles("asyncPipe.html", "asyncPipe.ts")
    myFixture.completeBasic()
    val variants = myFixture.getLookupElementStrings()!!
    assertThat(variants).doesNotContain("wait", "wake", "year", "xml", "stack")
    assertThat(variants).contains("username", "is_hidden", "email", "created_at", "updated_at")
  }

  @Test
  fun testAsyncPipeResolutionStrict(): Unit = timeoutRunBlocking {
    TypeScriptTestUtil.setStrictNullChecks(myFixture.project, myFixture.testRootDisposable)
    doTestAsyncPipeResolution()
  }

  @Test
  fun testAsyncPipeResolution(): Unit = timeoutRunBlocking {
    TypeScriptTestUtil.forceDefaultTsConfig(myFixture.project, myFixture.testRootDisposable)
    doTestAsyncPipeResolution()
  }

  @Test
  fun testAsyncNgIfAsContentAssist(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_16_2_8, Angular2TestModule.RXJS_7_8_1)
    myFixture.configureByFiles("ngIfAs.ts")
    myFixture.completeBasic()
    myFixture.checkResultByFile("ngIfAs.after.ts")
  }

  @Test
  fun testAsyncNgIfAsObjType(): Unit = timeoutRunBlocking {
    TypeScriptTestUtil.forceConfig(myFixture.project, null, myFixture.testRootDisposable)
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_8_2_14, Angular2TestModule.RXJS_6_4_0)
    myFixture.configureByFiles("ngIfAsObj.ts")
    readAction { assertEquals("{foo: Person}", (myFixture.getElementAtCaret() as JSTypeOwner).getJSType()!!.resolvedTypeText) }
  }

  @Test
  fun testAsyncNgIfAsObjTypeStrictCheck(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_8_2_14, Angular2TestModule.RXJS_6_4_0)
    TypeScriptTestUtil.setStrictNullChecks(myFixture.project, myFixture.testRootDisposable)
    myFixture.configureByFiles("ngIfAsObj.ts")
    readAction { assertEquals("{foo: Person|null}", (myFixture.getElementAtCaret() as JSTypeOwner).getJSType()!!.resolvedTypeText) }
  }

  @Test
  fun testMixinPipes(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_16_2_8, Angular2TestModule.ANGULAR_COMMON_16_2_8)
    myFixture.configureByFiles("mixinPipes.ts")
    myFixture.checkHighlighting()
  }

  @Test
  fun testContextAware(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_8_2_14, Angular2TestModule.RXJS_6_4_0)
    myFixture.configureByFiles("context-aware.html", "context-aware.ts")
    for (check in listOf(
      Pair("{{ 12 | }}", mutableListOf(
        "json (typeText='[<any> | json] : <string>'; priority=101.0; typeGreyed)",
        "i18nPlural (typeText='[<number> | i18nPlural:<{[p: string]: string}>:<s…'; priority=101.0; typeGreyed)")),
      Pair("{{ \"test\" | }}", mutableListOf(
        "json (typeText='[<any> | json] : <string>'; priority=101.0; typeGreyed)",
        "lowercase (typeText='[<string> | lowercase] : <string>'; priority=101.0; typeGreyed)",
        "titlecase (typeText='[<string> | titlecase] : <string>'; priority=101.0; typeGreyed)",
        "uppercase (typeText='[<string> | uppercase] : <string>'; priority=101.0; typeGreyed)")),
      Pair("{{ makePromise() | }}", mutableListOf(
        "json (typeText='[<any> | json] : <string>'; priority=101.0; typeGreyed)",
        "async (typeText='[<Promise<T>> | async] : <T>'; priority=101.0; typeGreyed)")),
      Pair("{{ makeObservable() | }}", mutableListOf(
        "json (typeText='[<any> | json] : <string>'; priority=101.0; typeGreyed)",
        "async (typeText='[<Observable<T>> | async] : <T>'; priority=101.0; typeGreyed)"))
    )) {
      withContext(Dispatchers.EDT) {
        myFixture.moveToOffsetBySignature(check.first.replace("|", "|<caret>"))
        myFixture.completeBasic()
      }
      assertEquals(ContainerUtil.sorted(check.second), Angular2TestUtil.renderLookupItems(myFixture, true, true)
                     .filter { item: String ->
                       (item.startsWith("json") || item.startsWith("i18nPlural")
                        || item.startsWith("lowercase") || item.startsWith("titlecase")
                        || item.startsWith("uppercase") || item.startsWith("async"))
                     }
                     .sorted(),
                   "Issue when checking: " + check.first)
    }
  }

  @Test
  fun testTypedPipe(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_16_2_8, Angular2TestModule.ANGULAR_CORE_16_2_8)
    myFixture.configureByFile("typedPipe.ts")
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.checkHighlighting()
  }
}
