// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.lang.javascript.JSCompletionFixture
import com.intellij.lang.javascript.JSTestUtils
import com.intellij.lang.javascript.JavaScriptBundle
import com.intellij.lang.javascript.TypeScriptTestUtil
import com.intellij.lang.javascript.inspections.JSUnresolvedReferenceInspection
import com.intellij.lang.javascript.inspections.JSUnusedGlobalSymbolsInspection
import com.intellij.lang.javascript.inspections.JSUnusedLocalSymbolsInspection
import com.intellij.lang.javascript.psi.JSFunction
import com.intellij.lang.javascript.psi.ecma6.TypeScriptFunction
import com.intellij.lang.javascript.psi.ecma6.impl.TypeScriptFieldImpl
import com.intellij.lang.javascript.psi.ecma6.impl.TypeScriptParameterImpl
import com.intellij.lang.typescript.formatter.TypeScriptCodeStyleSettings
import com.intellij.lang.typescript.inspections.TypeScriptUnresolvedReferenceInspection
import com.intellij.lang.typescript.inspections.TypeScriptValidateTypesInspection
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.resolveReference
import com.intellij.psi.PsiElement
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import com.intellij.xml.util.CheckDtdReferencesInspection
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestUtil
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2ContextTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/context"
  }

  private fun resolveReference(signature: String): PsiElement {
    return runReadActionBlocking { myFixture.resolveReference(signature) }
  }

  @Test
  fun testInlineTemplateCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("component.ts", "component.after.ts", "package.json")
  }

  @Test
  fun testInlineTemplateResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("component.after.ts", "package.json")
    val resolve = readAction { resolveReference("=\"onComple<caret>tedButton()") }
    readAction { assertEquals("component.after.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(JSFunction::class.java, resolve)
  }

  @Test
  fun testInlineTemplateMethodResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("templateMethod.ts", "package.json", "customer.ts", "customer2.ts")
    val resolve = readAction { resolveReference("ca<caret>ll()") }
    readAction { assertEquals("customer.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptFunction::class.java, resolve)
  }

  @Test
  fun testNonInlineTemplateCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.testCompletion(
      "template.completion.html", "template.html", "package.json",
      "template.completion.ts")
  }

  @Test
  fun testNonInlineTemplateResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("template.html", "package.json", "template.ts")
    val resolve = readAction { resolveReference("myCu<caret>") }
    readAction { assertEquals("template.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptFieldImpl::class.java, resolve)
  }

  @Test
  fun testNonInlineTemplateUsage2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(JSUnusedLocalSymbolsInspection::class.java, JSUnusedGlobalSymbolsInspection::class.java)
    myFixture.configureByFiles("template.usage.ts", "template.usage.html", "package.json")
    myFixture.checkHighlighting()
  }

  @Test
  fun testNonInlineTemplateMethodResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("templateMethod.html", "package.json", "templateMethod.ts", "customer.ts", "customer2.ts")
    val resolve = readAction { resolveReference("ca<caret>ll()") }
    readAction { assertEquals("customer.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptFunction::class.java, resolve)
  }

  @Test
  fun testNonInlineTemplateDefinitionResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("definition.html", "package.json", "definition.ts", "definition2.ts")
    val resolve = readAction { resolveReference("tit<caret>le") }
    readAction { assertEquals("definition.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptFieldImpl::class.java, resolve)
  }

  @Test
  fun testInlineTemplateDefinitionResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("definition.ts", "package.json", "definition2.ts")
    val resolve = readAction { resolveReference("tit<caret>le") }
    readAction { assertEquals("definition.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptFieldImpl::class.java, resolve)
  }

  @Test
  fun testNonInlineTemplatePropertyResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("definition2.html", "package.json", "definition2.ts")
    val resolve = readAction { resolveReference("check<caret>ed") }
    readAction { assertEquals("definition2.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptFieldImpl::class.java, resolve)
  }

  @Test
  fun testInlineTemplatePropertyResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("definition2.ts", "package.json")
    val resolve = readAction { resolveReference("check<caret>ed") }
    readAction { assertEquals("definition2.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptFieldImpl::class.java, resolve)
  }

  @Test
  fun testComponentFieldsFromConstructorResolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("template.constr.html", "template.constr.ts", "package.json")
    val resolve = readAction { resolveReference("myCu<caret>stomer") }
    readAction { assertEquals("template.constr.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptParameterImpl::class.java, resolve)
  }

  @Test
  fun testInlineComponentFieldsFromConstructorCompletion(): Unit = timeoutRunBlocking {
    myFixture.testCompletion(
      "template.constr.completion.ts", "template.constr.completion.after.ts",
      "package.json")
  }

  @Test
  fun testInlineTemplateCreateFunction2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createFunction.ts", "package.json")
    myFixture.launchAction(
      myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.method.intention.name", "fetchFromApi")))
    myFixture.checkResultByFile("createFunction.fixed.ts", true)
  }

  @Test
  fun testInlineTemplateCreateFunctionWithParam2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createFunctionWithParam.ts", "package.json")
    myFixture.launchAction(
      myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.method.intention.name", "fetchFromApi")))
    myFixture.checkResultByFile("createFunctionWithParam.fixed.ts", true)
  }

  @Test
  fun testInlineTemplateCreateFunctionEventEmitter2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createFunctionEventEmitter.ts", "package.json")
    myFixture.launchAction(
      myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.method.intention.name", "fetchFromApi")))
    myFixture.checkResultByFile("createFunctionEventEmitter.fixed.ts", true)
  }

  @Test
  fun testInlineTemplateCreateFunctionWithType2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createFunctionWithType.ts", "package.json")
    myFixture.launchAction(
      myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.method.intention.name", "fetchFromApi")))
    myFixture.checkResultByFile("createFunctionWithType.fixed.ts", true)
  }

  @Test
  fun testInlineTemplateCreateFunctionEventEmitterImplicit2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createFunctionEventEmitterImplicit.ts", "package.json")
    myFixture.launchAction(
      myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.method.intention.name", "fetchFromApi")))
    myFixture.checkResultByFile("createFunctionEventEmitterImplicit.fixed.ts", true)
  }

  @Test
  fun testInlineTemplateCreateField2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createField.ts", "package.json")
    myFixture.launchAction(myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.field.intention.name", "todo")))
    myFixture.checkResultByFile("createField.fixed.ts", true)
  }

  @Test
  fun testNonInlineTemplateCreateFunction2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createFunction.html", "createFunction.ts", "package.json")
    myFixture.launchAction(
      myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.method.intention.name", "fetchFromApi")))
    myFixture.checkResultByFile("createFunction.ts", "createFunction.fixed.ts", true)
  }

  @Test
  fun testNonInlineTemplateCreateField2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createField.html", "createField.ts", "package.json")
    myFixture.launchAction(myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.field.intention.name", "todo")))
    myFixture.checkResultByFile("createField.ts", "createField.fixed.ts", true)
  }

  @Test
  fun testNonInlineTemplateCreateFunctionDoubleClass2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
    myFixture.getAllQuickFixes("createFunctionDoubleClass.html", "createFunctionDoubleClass.ts", "package.json")
    myFixture.launchAction(
      myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.method.intention.name", "fetchFromApi")))
    myFixture.checkResultByFile("createFunctionDoubleClass.ts", "createFunctionDoubleClass.fixed.ts", true)
  }

  @Test
  fun testCreateFieldWithExplicitPublicModifier(): Unit = timeoutRunBlocking {
    JSTestUtils.testWithTempCodeStyleSettings<RuntimeException>(myFixture.project) { settings: CodeStyleSettings ->
      settings.getCustomSettings(TypeScriptCodeStyleSettings::class.java).USE_PUBLIC_MODIFIER = true
      myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java)
      myFixture.configureByFiles("createFieldWithExplicitPublic.html", "createFieldWithExplicitPublic.ts", "package.json")
      myFixture.launchAction(
        myFixture.findSingleIntention(JavaScriptBundle.message("javascript.create.field.intention.name", "unresolved")))
      myFixture.checkResultByFile("createFieldWithExplicitPublic.ts", "createFieldWithExplicitPublic.fixed.ts", true)
    }
  }

  @Test
  fun testFixSignatureMismatchFromUsageInTemplate(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptValidateTypesInspection::class.java)
    myFixture.getAllQuickFixes("changeMethodSignature.html", "changeMethodSignature.ts", "package.json")
    val fixTitle = JavaScriptBundle.message("change.method.signature.fix.text", "HeroDetailComponent.save()")
    myFixture.launchAction(myFixture.findSingleIntention(fixTitle))
    myFixture.checkResultByFile("changeMethodSignature.ts", "changeMethodSignature.fixed.ts", true)
  }

  @Test
  fun testOverriddenMethods(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("overriddenMethods.ts", "package.json")
    myFixture.completeBasic()
    assertEquals(listOf("\$any (tailText='(arg: any)" + JSCompletionFixture.getLocationPresentation(null,
                                                                                                         "overriddenMethods.ts") + "'; typeText='any')",
                        "bar (tailText='()'; typeText='string')",
                        "bar (tailText='(test: boolean)'; typeText='string')",
                        "bar (tailText='(test: string)'; typeText='string')",
                        "foo (tailText=null; typeText='string')"),
                 ContainerUtil.sorted(Angular2TestUtil.renderLookupItems(myFixture, false, true, true, true)))
  }

  @Test
  fun testNonNullAssertionResolutionTypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("nonNullAssertion.html", "nonNullAssertion.ts", "package.json", "customer.ts", "customer2.ts")
    val resolve = readAction { resolveReference("ca<caret>ll()") }
    readAction { assertEquals("customer.ts", resolve.getContainingFile().getName()) }
    assertInstanceOf(TypeScriptFunction::class.java, resolve)
  }

  @Test
  fun testES6Refactorings(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("package.json")
    myFixture.configureByText("test.html", "{{ 'foo<caret>'}}")
    assertThat(myFixture.filterAvailableIntentions("Replace with template string")).isNullOrEmpty()
  }

  @Test
  fun testGenericParentClassMembers(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureByFiles("genericParentClassMembers.html", "genericParentClassMembers.ts",
                               "ng_for_of.ts", "iterable_differs.ts", "package.json")
    myFixture.checkHighlighting()
    assertEquals("""
                   {
                     someName: string;
                     someValue: number;
                   }
                   """.trimIndent(),
                 readAction { myFixture.resolveReference("item.some<caret>Name").getParent().getText() })
  }

  @Test
  fun testUnionsWithoutTypeGuardSupport(): Unit = timeoutRunBlocking {
    TypeScriptTestUtil.forceConfig(myFixture.project, null, myFixture.testRootDisposable)
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java, JSUnresolvedReferenceInspection::class.java)
    myFixture.configureByFiles("unions.ts", "ng_for_of.ts", "iterable_differs.ts", "package.json")
    myFixture.checkHighlighting()
  }

  @Test
  fun testNgspEntityNoNg(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(CheckDtdReferencesInspection())
    myFixture.configureByFiles("ngsp-no-ng.html")
    myFixture.checkHighlighting()
  }

  @Test
  fun testNgspEntityWithNg(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(CheckDtdReferencesInspection())
    myFixture.configureByFiles("ngsp-with-ng.html", "package.json")
    myFixture.checkHighlighting()
  }

  @Test
  fun testNgspEntityCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("package.json")
    myFixture.configureByText("foo.html", "&ng<caret>")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("ngsp")
  }
}
