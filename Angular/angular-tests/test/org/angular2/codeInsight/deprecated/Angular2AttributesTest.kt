// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.codeInsight.daemon.impl.analysis.XmlUnboundNsPrefixInspection
import com.intellij.codeInspection.htmlInspections.HtmlUnknownAttributeInspection
import com.intellij.codeInspection.htmlInspections.RequiredAttributesInspection
import com.intellij.lang.javascript.TypeScriptTestUtil
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider
import com.intellij.lang.javascript.inspections.JSUnresolvedReferenceInspection
import com.intellij.lang.javascript.psi.JSField
import com.intellij.lang.javascript.psi.JSFunction
import com.intellij.lang.javascript.psi.JSLiteralExpression
import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.lang.javascript.psi.ecma6.ES6Decorator
import com.intellij.lang.javascript.psi.ecma6.TypeScriptField
import com.intellij.lang.javascript.psi.resolve.JSSimpleTypeProcessor
import com.intellij.lang.javascript.psi.resolve.JSTypeEvaluator
import com.intellij.lang.javascript.psi.types.JSNamedType
import com.intellij.lang.typescript.inspections.TypeScriptUnresolvedReferenceInspection
import com.intellij.lang.typescript.inspections.TypeScriptValidateTypesInspection
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.util.registry.Registry
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.search.PsiLinkedPolySymbol
import com.intellij.polySymbols.testFramework.checkGotoDeclaration
import com.intellij.polySymbols.testFramework.checkListByFile
import com.intellij.polySymbols.testFramework.doCompletionItemsTest
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.polySymbols.testFramework.multiResolveSymbolReference
import com.intellij.polySymbols.testFramework.renderLookupItems
import com.intellij.polySymbols.testFramework.resolvePolySymbolReference
import com.intellij.polySymbols.testFramework.resolveReference
import com.intellij.polySymbols.testFramework.resolveToPolySymbolSource
import com.intellij.polySymbols.utils.PolySymbolDelegate.Companion.unwrapAllDelegates
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import com.intellij.xml.util.XmlInvalidIdInspection
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.angular2.entities.Angular2Directive
import org.angular2.entities.Angular2DirectiveAttribute
import org.angular2.entities.Angular2DirectiveProperty
import org.angular2.entities.Angular2DirectiveSelectorSymbol
import org.angular2.entities.Angular2EntitiesProvider.getComponent
import org.angular2.entities.source.Angular2SourceDirectiveVirtualProperty
import org.angular2.inspections.AngularUndefinedBindingInspection
import org.angular2.lang.html.psi.Angular2HtmlAttrVariable
import org.angular2.web.Angular2BindingPatternProperty
import org.angular2.web.Angular2ErrorSymbolProperty
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
// Let's ensure we don't get PolySymbols registry stack overflows randomly
@RegistryKey(key = "platform.random.idempotence.check.rate", value = "1")
class Angular2AttributesTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)
  private lateinit var testMethodName: String

  @Throws(Exception::class)
  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testMethodName = testInfo.testMethod.get().name
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/attributes"
  }

  private fun resolveReference(signature: String): PsiElement {
    return runReadActionBlocking { myFixture.resolveReference(signature) }
  }

  private fun resolvePolySymbolReference(signature: String): PolySymbol {
    return runReadActionBlocking { myFixture.resolvePolySymbolReference(signature) }
  }

  private fun resolveToPolySymbolSource(signature: String): PsiElement {
    return runReadActionBlocking { myFixture.resolveToPolySymbolSource(signature) }
  }

  private fun assertUnresolvedReference(signature: String) {
    runReadActionBlocking { Angular2TestUtil.assertUnresolvedReference(signature, myFixture) }
  }

  @Test
  fun testSrcBinding20(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("srcBinding.html", "package.json")
    myFixture.enableInspections(RequiredAttributesInspection::class.java,
                                HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.checkHighlighting()
  }

  @Test
  fun testEventHandlers2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("event.html", "package.json")
    myFixture.enableInspections(RequiredAttributesInspection::class.java,
                                HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.checkHighlighting()
  }

  @Test
  fun testEventHandlersStandardCompletion2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("event.html", "custom.ts", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("(mouseover)")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<some-tag <caret>>") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("(mouseover)")
  }

  @Test
  fun testBindingStandardCompletion2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("bindingHtml.html", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("[value]")
  }

  @Test
  fun testStandardCompletion(): Unit = timeoutRunBlocking {
    TypeScriptTestUtil.setStrictNullChecks(myFixture.project, myFixture.testRootDisposable)
    myFixture.configureByFiles("custom.ts", "package.json")
    myFixture.configureByText("test.html", "<some-tag <caret>")
    myFixture.completeBasic()
    myFixture.checkListByFile(myFixture.renderLookupItems(true, true, true, false)
                                .filter { !it.contains("w3c") && !it.contains("aria-") },
                              "standardCompletion.txt", false)
  }

  @Test
  fun testTemplateReferenceDeclarations2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("variable.html", "custom.ts", "package.json")
    myFixture.enableInspections(RequiredAttributesInspection::class.java,
                                HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.checkHighlighting()
  }

  @Test
  fun testTemplateReferenceCompletion2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("binding.html", "package.json")
    myFixture.completeBasic()
    myFixture.checkResultByFile("binding.after.html")
  }

  @Test
  fun testVariableCompletion2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngTemplate.html", "package.json")
    myFixture.completeBasic()
    myFixture.checkResultByFile("ngTemplate.after.html")
  }

  @Test
  fun testTemplateReferenceCompletion2Inline(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("binding.ts", "package.json")
    myFixture.completeBasic()
    myFixture.checkResultByFile("binding.after.ts")
  }

  @Test
  fun testTemplateReferenceSmart2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("binding.type.html", "package.json")
    val file = myFixture.getFile()
    val offset = Angular2TestUtil.findOffsetBySignature("user<caret>name,", file)
    val ref = readAction { PsiTreeUtil.getParentOfType(file.findElementAt(offset), JSReferenceExpression::class.java) }
    val processor = JSSimpleTypeProcessor()
    readAction { JSTypeEvaluator.evaluateTypes(ref!!, file, processor) }
    val type = processor.getType()
    assertInstanceOf(JSNamedType::class.java, type)
    assertEquals("HTMLInputElement", type!!.typeText)
  }

  @Test
  fun testTemplateReferenceResolve2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("binding.after.html", "package.json")
    val resolve = resolveReference("\$event, user<caret>name")
    assertInstanceOf(Angular2HtmlAttrVariable::class.java, resolve)
    readAction { assertEquals("binding.after.html", resolve.getContainingFile().getName()) }
    assertEquals("#username", resolve.getParent().getParent().getText())
  }

  @Test
  fun testVariableResolve2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngTemplate.after.html", "package.json")
    val resolve = resolveReference("{{my_<caret>user")
    assertInstanceOf(Angular2HtmlAttrVariable::class.java, resolve)
    assertEquals(Angular2HtmlAttrVariable.Kind.LET, (resolve as Angular2HtmlAttrVariable).kind)
    readAction { assertEquals("ngTemplate.after.html", resolve.getContainingFile().getName()) }
    assertEquals("let-my_user", resolve.getParent().getParent().getText())
  }

  @Test
  fun testTemplateReferenceResolve2Inline(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("binding.after.ts", "package.json")
    val resolve = resolveReference("in<caret>put_el.")
    assertInstanceOf(Angular2HtmlAttrVariable::class.java, resolve)
    assertEquals(Angular2HtmlAttrVariable.Kind.REFERENCE, (resolve as Angular2HtmlAttrVariable).kind)
    readAction {
      assertEquals("binding.after.ts", resolve.getContainingFile().getName())
      assertEquals("#input_el", resolve.getParent().getParent().getText())
    }
  }

  @Test
  fun testBindingCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("object_binding.html", "package.json", "object.ts")
    myFixture.completeBasic()
    myFixture.type("\n")
    myFixture.checkResultByFile("object_binding.after.html")
  }

  @Test
  fun testBindingResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("object_binding.after.html", "package.json", "object.ts")
    val resolve = resolveToPolySymbolSource("[mod<caret>el]")
    assertEquals("object.ts", resolve.getContainingFile().getName())
    assertInstanceOf(JSField::class.java, resolve)
  }

  @Test
  fun testBindingResolve2TypeScriptInputInDecorator(): Unit = timeoutRunBlocking {
    myFixture.copyFileToProject("object_in_dec.ts")
    myFixture.configureByFiles("object_binding.after.html", "package.json")
    val resolve = readAction { myFixture.resolvePolySymbolReference("[mod<caret>el]").psiContext }
    assertNotNull(resolve)
    assertEquals("object_in_dec.ts", readAction { resolve!!.getContainingFile().getName() })
    assertInstanceOf(JSLiteralExpression::class.java, resolve)
    val dec = readAction { PsiTreeUtil.getContextOfType(resolve, ES6Decorator::class.java)!! }
    val component: Angular2Directive = readAction { getComponent(dec)!! }
    runReadActionBlocking { JSTypeEvaluationLocationProvider.withTypeEvaluationLocation(myFixture.file) {
      assertEquals(ContainerUtil.newHashSet("model", "id", "oneTime", "oneTimeList"),
                   component.inputs.mapTo(HashSet(), Angular2DirectiveProperty::name))
      assertEquals(setOf("complete"),
                   component.outputs.mapTo(HashSet(), Angular2DirectiveProperty::name))
      assertEquals(ContainerUtil.newHashSet("testAttrOne", "testAttrTwo", "testAttrThree"),
                   component.attributes.mapTo(HashSet(), Angular2DirectiveAttribute::name))
    } }
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("[model]=\"\"<caret>") }
    myFixture.type(' ')
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("testAttrOne", "testAttrTwo", "testAttrThree")
  }

  @Test
  fun testBindingCompletionViaBase2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("object_binding_via_base.html", "package.json", "inheritor.ts", "object.ts")
    myFixture.completeBasic()
    myFixture.type("\n")
    myFixture.checkResultByFile("object_binding_via_base.after.html")
  }

  @Test
  fun testBindingResolveViaBase2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("object_binding_via_base.after.html", "package.json", "inheritor.ts", "object.ts")
    val resolve = resolveToPolySymbolSource("[mod<caret>el]")
    assertEquals("object.ts", resolve.getContainingFile().getName())
    assertInstanceOf(JSField::class.java, resolve)
  }

  @Test
  fun testBindingOverride2CompletionTypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("object_binding.html", "package.json", "objectOverride.ts")
    myFixture.completeBasic()
    myFixture.type("\n")
    myFixture.checkResultByFile("object_binding.after.html")
  }

  @Test
  fun testBindingAttributeCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attribute_binding.html", "package.json", "object.ts")
    myFixture.completeBasic()
    myFixture.type("\n")
    myFixture.checkResultByFile("attribute_binding.after.html")
  }

  @Test
  fun testBindingAttributeResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attribute_binding.after.html", "package.json", "object.ts")
    val resolve = resolveToPolySymbolSource("[mod<caret>el]")
    assertEquals("object.ts", resolve.getContainingFile().getName())
    assertInstanceOf(JSField::class.java, resolve)
  }

  @Test
  fun testOneTimeBindingAttributeCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attribute_one_time_binding.html", "package.json", "object.ts")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("model", "oneTime", "oneTimeList")
  }

  @Test
  fun testOneTimeBindingAttributeCompletion3TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attribute_one_time_binding.html", "package.json", "object.ts")
    myFixture.completeBasic()
    myFixture.type("onetli\n")
    myFixture.checkResultByFile("attribute_one_time_binding.after.html")
  }

  @Test
  fun testOneTimeBindingAttributeResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attribute_one_time_binding.after.html", "package.json", "object.ts")
    val resolve = resolveToPolySymbolSource("one<caret>TimeList")
    assertEquals("object.ts", resolve.getContainingFile().getName())
    assertInstanceOf(JSField::class.java, resolve)
  }

  @Test
  fun testOneTimeBindingAttributeCompletion2JavaScript(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_MATERIAL_7_2_1)
    myFixture.configureByFiles("compiled_binding.html")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("color")
  }

  @Test
  fun testOneTimeBindingAttributeCompletion2ES6(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_MATERIAL_7_2_1)
    myFixture.configureByFiles("compiled_binding.html")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("color")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("tabIndex")
  }

  @Test
  fun testBindingAttributeFunctionCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attribute_binding.html", "package.json", "object_with_function.ts")
    myFixture.completeBasic()
    myFixture.type("\n")
    myFixture.checkResultByFile("attribute_binding.after.html")
  }

  @Test
  fun testBindingAttributeFunctionResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attribute_binding.after.html", "package.json", "object_with_function.ts")
    val resolve = resolveToPolySymbolSource("[mod<caret>el]")
    assertEquals("object_with_function.ts", resolve.getContainingFile().getName())
    assertInstanceOf(JSFunction::class.java, resolve)
  }

  @Test
  fun testEventHandlerCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("object_event.html", "package.json", "object.ts")
    myFixture.completeBasic()
    myFixture.checkResultByFile("object_event.after.html")
  }

  @Test
  fun testEventHandlerResolve2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("object_event.after.html", "package.json", "object.ts")
    val resolve = resolveToPolySymbolSource("(co<caret>mplete)")
    assertEquals("object.ts", resolve.getContainingFile().getName())
    assertInstanceOf(JSField::class.java, resolve)
  }

  @Test
  fun testEventHandlerOverrideCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("object_event.html", "package.json", "objectOverride.ts")
    myFixture.completeBasic()
    myFixture.checkResultByFile("object_event.after.html")
  }

  @Test
  fun testForCompletion2TypeScript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("for2.html", "ng_for_of.ts", "package.json")
    val offsetBySignature = Angular2TestUtil.findOffsetBySignature("ngF<caret>", myFixture.getFile())
    withContext(Dispatchers.EDT) { myFixture.getEditor().getCaretModel().moveToOffset(offsetBySignature) }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("ngFor", "[ngForOf]")
  }

  @Test
  fun testForOfResolve2Typescript(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("for2.html", "ng_for_of.ts", "package.json")
    val resolve = resolvePolySymbolReference("ngF<caret>")
    assertEquals("ng_for_of.ts", resolve.psiContext!!.getContainingFile().getName())
    assertEquals("ngFor", resolve.name)
    readAction { assertEquals("@Directive({selector: '[ngFor][ngForOf]'})", Angular2TestUtil.getDirectiveDefinitionText(resolve.psiContext)) }
  }

  @Test
  fun testForCompletion2Javascript(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0)
    myFixture.configureByFiles("for2.html")
    val offsetBySignature = Angular2TestUtil.findOffsetBySignature("ngF<caret>", myFixture.getFile())
    withContext(Dispatchers.EDT) { myFixture.getEditor().getCaretModel().moveToOffset(offsetBySignature) }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("ngFor", "[ngForOf]")
  }

  @Test
  fun testIfCompletion4JavascriptUmd(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0)
    myFixture.configureByFiles("if4.html")
    val offsetBySignature = Angular2TestUtil.findOffsetBySignature("*<caret>", myFixture.getFile())
    withContext(Dispatchers.EDT) { myFixture.getEditor().getCaretModel().moveToOffset(offsetBySignature) }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("*ngIf")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("ngIf")
  }

  @Test
  fun testForTemplateCompletion2Javascript(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0)
    myFixture.configureByFiles("for2Template.html")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("*ngFor")
  }

  @Test
  fun testForOfResolve2Javascript(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0)
    myFixture.configureByFiles("for2.html")
    val resolve = readAction { myFixture.resolvePolySymbolReference("ngF<caret>") }
    assertEquals("ng_for_of.d.ts", resolve.psiContext!!.getContainingFile().getName())
  }

  @Test
  fun testTemplateUrl20Completion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("custom.ts", "package.json", "custom.html")
    val offsetBySignature = Angular2TestUtil.findOffsetBySignature("templateUrl: '<caret>", myFixture.getFile())
    withContext(Dispatchers.EDT) { myFixture.getEditor().getCaretModel().moveToOffset(offsetBySignature) }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("custom.ts", "package.json", "custom.html")
  }

  @Test
  fun testTemplateUrl20Resolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("custom.template.ts", "package.json", "custom.html")
    val resolve = resolveReference("templateUrl: '<caret>")
    assertInstanceOf(PsiFile::class.java, resolve)
    assertEquals("custom.html", (resolve as PsiFile).getName())
  }

  @Test
  fun testStyleUrls20Completion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("custom.ts", "package.json", "custom.html")
    val offsetBySignature = Angular2TestUtil.findOffsetBySignature("styleUrls: ['<caret>", myFixture.getFile())
    withContext(Dispatchers.EDT) { myFixture.getEditor().getCaretModel().moveToOffset(offsetBySignature) }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("custom.ts", "package.json", "custom.html")
  }

  @Test
  fun testStyleUrls20Resolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("custom.style.ts", "package.json", "custom.html")
    val resolve = resolveReference("styleUrls: ['<caret>")
    assertInstanceOf(PsiFile::class.java, resolve)
    assertEquals("custom.html", (resolve as PsiFile).getName())
  }

  @Test
  fun testBindingNamespace(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("bindingNamespace.html", "package.json")
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java,
                                XmlUnboundNsPrefixInspection::class.java)
    myFixture.checkHighlighting()
  }

  @Test
  fun testEventNamespace(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("eventNamespace.html", "package.json")
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java,
                                XmlUnboundNsPrefixInspection::class.java)
    myFixture.checkHighlighting()
  }

  @Test
  fun testCaseCompletion2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("case.html", "ng_for_of.ts", "package.json")
    myFixture.completeBasic()
    myFixture.checkResultByFile("case.after.html")
  }

  @Test
  fun testMaterialSelectors(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_MATERIAL_7_2_1)
    myFixture.configureByFiles("material.html")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("mat-icon-button", "mat-raised-button")
  }

  @Test
  fun testComplexSelectorList2(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.IONIC_ANGULAR_3_0_1)
    myFixture.configureByFiles("div.html")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("ion-item")
  }

  @Test
  fun testSelectorListSpaces(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("spaces.html", "package.json", "spaces.ts")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("other-attr")
  }

  @Test
  fun testSelectorListSpaces2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("spaces.html", "package.json", "spaces.ts")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("other-attr")
  }

  @Test
  fun testId(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(XmlInvalidIdInspection::class.java)
    myFixture.configureByFiles("id.html", "package.json", "object.ts")
    myFixture.checkHighlighting()
  }

  @Test
  fun testNgNoValidateReference(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngNoValidate.html", "ng_no_validate_directive.ts", "package.json")
    val resolve = resolvePolySymbolReference("ng<caret>NativeValidate")
    assertInstanceOf(Angular2DirectiveSelectorSymbol::class.java, resolve.unwrapAllDelegates())
    assertEquals("ng_no_validate_directive.ts", resolve.psiContext!!.getContainingFile().getName())
  }

  @Test
  fun testSelectorBasedAttributesCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("selectorBasedAttributes.ts", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("myInput", "[myInput]", "(myOutput)", "[mySimpleBindingInput]", "mySimpleBindingInput", "myPlain", "myInOut", "[myInOut]", "[(myInOut)]", "fake", "[fake]", "[(fake)]", "(fakeChange)")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("(myInput)", "[(myInput)]", "myOutput", "[myOutput]", "[(myOutput)]", "(mySimpleBindingInput)", "[(mySimpleBindingInput)]", "[myPlain]", "(myPlain)", "[(myPlain)]", "(myInOut)", "myInOutChange", "(myInOutChange)", "[myInOutChange]", "[(myInOutChange)]", "(fake)", "fakeChange, [fakeChange], [(fakeChange)]")
  }

  @Test
  fun testSelectorBasedAttributesNavigation(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("selectorBasedAttributes.ts", "package.json")
    val attrWrap = listOf(Pair("", ""), Pair("[", "]"), Pair("(", ")"), Pair("[(", ")]"))
    for ((name, checks) in java.util.Map.of( // <simple><input><output><inout>
      // x -> no resolve, p -> resolve to property, s -> resolve to selector
      "myInput", "ppxx",
      "mySimpleBindingInput", "ppxx",
      "myPlain", "sxxx",
      "myOutput", "xxpx",
      "myInOut", "ppxp",
      "myInOutChange", "xxpx",
      "fake", "vvxv",
      "fakeChange", "sxvx")) {
      for (i in attrWrap.indices) {
        val wrap = attrWrap[i]
        val ref = runReadActionBlocking { myFixture.multiResolveSymbolReference(wrap.first + "<caret>" + name + wrap.second + "=") }
          .filterIsInstance<PolySymbol>()
          .filter { s: PolySymbol ->
            s[Angular2ErrorSymbolProperty] != true
            && s[Angular2BindingPatternProperty] != true
          }
        val sources = runReadActionBlocking { ref.map { it.psiContext } }
        val messageStart = "Attribute " + wrap.first + name + wrap.second
        when (checks[i]) {
          'x' -> assertEquals(emptyList<Any>(), ref, "$messageStart should not resolve")
          'p' -> {
            assertNotNull(ref, "$messageStart should have reference")
            assert(
              sources.all { TypeScriptField::class.java.isInstance(it) }) {
              messageStart + " should resolve to TypeScriptField instead of " +
              sources
            }
          }
          's' -> {
            assertNotNull(ref, "$messageStart should have reference")
            assert(
              ref.all { it.unwrapAllDelegates() is Angular2DirectiveSelectorSymbol }) {
              messageStart + " should resolve to Angular2DirectiveSelectorElement instead of " +
              ref
            }
          }
          'v' -> {
            assertNotNull(ref, "$messageStart should have reference")
            assert(
              ref.all { it.unwrapAllDelegates() is Angular2SourceDirectiveVirtualProperty }) {
              messageStart + " should resolve to Angular2SourceDirectiveVirtualProperty instead of " +
              ref
            }
            assert(
              sources.all { JSLiteralExpression::class.java.isInstance(it) }) {
              messageStart + " should resolve to JSLiteralExpression instead of " +
              sources
            }
          }
          else -> throw IllegalStateException("wrong char: " + checks[i])
        }
      }
    }
  }

  @Test
  fun testExportAs(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptUnresolvedReferenceInspection::class.java,
                                JSUnresolvedReferenceInspection::class.java,
                                TypeScriptValidateTypesInspection::class.java)
    myFixture.configureByFiles("exportAs.ts", "package.json")
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testMultipleExportAsNames(): Unit = timeoutRunBlocking {
    Registry.get("ide.completion.variant.limit").setValue(10000, myFixture.testRootDisposable)
    myFixture.configureByFiles("exportAsMultipleNames.ts", "package.json")
    for (name in mutableListOf("r", "f", "g")) {
      withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("{{ $name.<caret> }}") }
      myFixture.completeBasic()
      if (name == "g") {
        assertThat(myFixture.getLookupElementStrings()!!).contains("length", "type")
      }
      else {
        assertThat(myFixture.getLookupElementStrings()!!).contains("foo")
        assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("split", "length", "type")
      }
    }
  }

  @Test
  fun testStandardPropertiesOnComponent(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("std_props_on_component.html", "one_time_binding.ts", "package.json")
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testCaseInsensitiveAttrNames(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("case_insensitive.html", "one_time_binding.ts", "package.json")
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testCodeCompletionWithNotSelector(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_ROUTER_4_0_0)
    myFixture.configureByFiles("contentAssistWithNotSelector.html")
    myFixture.completeBasic()
  }

  @Test
  fun testNoLifecycleHooksInCodeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("lifecycleHooks.ts", "package.json")
    myFixture.completeBasic()
    assertEquals(listOf("\$any", "testOne", "testTwo", "testing"),
                 ContainerUtil.sorted(Angular2TestUtil.renderLookupItems(myFixture, false, false, true)))
  }

  @Test
  fun testDecoratorInGetter(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("decoratorInGetter.ts", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("[age]")
  }

  @Test
  fun testStandardTagProperties(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("standardTagProperties.ts", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("[autofocus]", "[readOnly]", "[selectionDirection]", "[innerHTML]", "(auxclick)", "(blur)", "(click)", "(paste)", "(webkitfullscreenchange)")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("innerHTML")
  }

  @Test
  fun testNgIfAsCodeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngIfAs.ts", "package.json")
    myFixture.completeBasic()
    myFixture.checkResultByFile("ngIfAs.after.ts")
  }

  @Test
  fun testCodeCompletionItemsTypes(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attributeTypes.ts", "lib.dom.d.ts", "package.json")
    myFixture.completeBasic()
    assertThat(Angular2TestUtil.renderLookupItems(myFixture, false, true)).contains("plainBoolean (typeText='boolean')", "[plainBoolean] (typeText='boolean')", "simpleStringEnum (typeText='MyType')", "[simpleStringEnum] (typeText='MyType')", "(my-event) (typeText='MyEvent')", "(problematicOutput) (typeText=null)", "(complex-event) (typeText='MyEvent | MouseEvent')", "(click) (typeText='PointerEvent')", "(blur) (typeText='FocusEvent')", "(focusin) (typeText='FocusEvent')", "(copy) (typeText='ClipboardEvent')", "(transitionend) (typeText='TransitionEvent')", "[innerHTML] (typeText='string')")
  }

  @Test
  fun testMatchedDirectivesProperties(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0, Angular2TestModule.ANGULAR_FORMS_4_0_0)
    myFixture.configureByFiles("attributeTypes.ts", "lib.dom.d.ts")
    myFixture.completeBasic()
    assertThat(Angular2TestUtil.renderLookupItems(myFixture, true, false)).contains("plainBoolean (priority=100.0; bold)", "[plainBoolean] (priority=100.0; bold)", "simpleStringEnum (priority=100.0; bold)", "[simpleStringEnum] (priority=100.0; bold)", "(my-event) (priority=100.0; bold)", "(ngModelChange) (priority=100.0; bold)", "[fooInput] (priority=100.0; bold)", "[disabled] (priority=100.0; bold)", "[bar] (priority=50.0)", "(click) (priority=50.0)", "(blur) (priority=50.0)", "[innerHTML] (priority=50.0)", "*ngIf (priority=50.0)", "[attr. (priority=0.0)")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("[ngModel]", "ngModel", "[matchedPlainBoolean]")
  }

  @Test
  fun testCodeCompletionOneTimeSimpleStringEnum(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attributeTypes.ts", "package.json")
    myFixture.completeBasic()
    myFixture.type("simpleS\n")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("off", "polite", "assertive")
  }

  @Test
  fun testCodeCompletionOneTimeSimpleStringEnumSetter(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attributeTypes.ts", "package.json")
    myFixture.completeBasic()
    myFixture.type("setterSi\n")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("off", "polite", "assertive")
  }

  @Test
  fun testCodeCompletionOneTimeBoolean(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attributeTypes.ts", "package.json")
    myFixture.completeBasic()
    //test no auto-value completion
    myFixture.type("plainB\n=")
    myFixture.completeBasic()
    //test type
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("plainBoolean", "true", "false")
  }

  @Test
  fun testCodeCompletionDefaultJSEventType(): Unit = timeoutRunBlocking {
    TypeScriptTestUtil.forceDefaultTsConfig(myFixture.project, myFixture.testRootDisposable)
    myFixture.configureByFiles("attributeTypes.ts", "lib.dom.d.ts", "package.json")
    myFixture.completeBasic()
    myFixture.type("(clic\n\$event.")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("x", "y", "layerX", "layerY", "altKey", "button", "clientX", "clientY", "isTrusted", "timeStamp")
  }

  @Test
  fun testAttrCompletions(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attrTest.ts", "package.json")
    myFixture.completeBasic()
    myFixture.type("att\n")
    myFixture.type("acc\n")
    withContext(Dispatchers.EDT) { myFixture.checkGotoDeclaration("[attr.ac<caret>cesskey]=\"\"", "attribute <caret>accesskey", "common.rnc") }
  }

  @Test
  fun testAttrCompletionsCustomTag(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attrTestCustom.ts", "package.json")
    myFixture.completeBasic()
    myFixture.type("[attr.")
    assertThat(myFixture.getLookupElementStrings()!!).contains("about]", "accesskey]", "id]", "style]", "title]", "aria-atomic]")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("innerHTML]")
    myFixture.type("acc\n")

    withContext(Dispatchers.EDT) { myFixture.checkGotoDeclaration("[attr.ac<caret>cesskey]=\"\"", "attribute <caret>accesskey", "common.rnc") }
  }

  @Test
  fun testAttrCompletions2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("div.html", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("[attr.")
    myFixture.type("att\n")
    // TODO - make web-types insert ']' - should be "<div [attr.]" here
    assertEquals("<div [attr.", myFixture.getFile().getText())
    myFixture.type("aat\n")
    withContext(Dispatchers.EDT) { myFixture.checkGotoDeclaration("[attr.aria-atomic<caret>]=\"\"", "attribute <caret>aria-atomic", "aria.rnc") }
  }

  @Test
  fun testCanonicalCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("div.html", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("bind-", "bindon-", "on-", "ref-")
    myFixture.type("bind-")
    assertThat(myFixture.getLookupElementStrings()!!).contains("tabIndex", "innerHTML")
    myFixture.type("iH\n")
    val element = resolveToPolySymbolSource("bind-inner<caret>HTML")
    assertEquals("lib.dom.d.ts", element.getContainingFile().getName())
  }

  @Test
  fun testAttrCompletionsCanonical(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attrTest.ts", "package.json")
    myFixture.completeBasic()
    myFixture.type("bind-")
    assertThat(myFixture.getLookupElementStrings()!!).contains("attr.")
    myFixture.type("attr\naat\n")
    withContext(Dispatchers.EDT) { myFixture.checkGotoDeclaration("bind-attr.aria-atomic<caret>=\"\"", "attribute <caret>aria-atomic", "aria.rnc") }
  }

  @Test
  fun testExtKeyEvent(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attrTest.ts", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("(keyup.", "(keydown.")
    myFixture.type("keyd.\n")
    readAction { assertEquals("(keydown.", myFixture.getFile().findElementAt(myFixture.getCaretOffset() - 1)!!.getText()) }
    assertThat(myFixture.getLookupElementStrings()!!).contains("meta.", "control.", "shift.", "alt.", "escape)", "home)")
    myFixture.type("alt.")
    readAction { assertEquals("(keydown.alt.", myFixture.getFile().findElementAt(myFixture.getCaretOffset() - 1)!!.getText()) }
    assertThat(myFixture.getLookupElementStrings()!!).contains("meta.", "control.", "escape)", "home)")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("alt.")
    myFixture.type("ins\n")
    readAction { assertEquals("<div (keydown.alt.insert)=\"\"", myFixture.getFile().getText()) }
  }

  @Test
  fun testExtKeyEventCanonical(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("attrTest.ts", "package.json")
    myFixture.completeBasic()
    myFixture.type("on-")
    assertThat(myFixture.getLookupElementStrings()!!).contains("keyup.", "keydown.")
    myFixture.type("keyu.\n")
    readAction { assertEquals("on-keyup.", myFixture.getFile().findElementAt(myFixture.getCaretOffset() - 1)!!.getText()) }
    assertThat(myFixture.getLookupElementStrings()!!).contains("meta.", "control.", "shift.", "alt.", "escape", "home")
    myFixture.type("alt.")
    readAction { assertEquals("on-keyup.alt.", myFixture.getFile().findElementAt(myFixture.getCaretOffset() - 1)!!.getText()) }
    assertThat(myFixture.getLookupElementStrings()!!).contains("meta.", "control.", "escape", "home")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("alt.")
    myFixture.type("m.\n")
    readAction { assertEquals("on-keyup.alt.meta.", myFixture.getFile().findElementAt(myFixture.getCaretOffset() - 1)!!.getText()) }
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("alt.", "meta.")
    myFixture.type("esca\n")
    val source = resolvePolySymbolReference("on-keyup.alt.meta.<caret>escape=\"\"")
    assertEquals("Extended event special key", source.name)
  }

  @Test
  fun testExtKeyEventsInspections(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.configureByFiles("extKeyEvents.html", "custom.ts", "package.json")
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testAttributeNameMapping(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.configureByFiles("attributeNameMapping.html", "package.json")
    myFixture.checkHighlighting()
  }

  @Test
  fun testMultiSelectorTemplateBindings(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("multi-selector-template-bindings.html", "multi-selector-template-bindings.ts", "package.json")
    myFixture.completeBasic()
    assertEquals(mutableListOf("*appIf", "*appUnless"),
                 ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
    assertEquals("multi-selector-template-bindings.ts",
                 resolveToPolySymbolSource("*app<caret>If=").getContainingFile().getName())
    assertEquals("multi-selector-template-bindings.ts",
                 resolveToPolySymbolSource("*app<caret>Unless=").getContainingFile().getName())
    assertUnresolvedReference("*app<caret>Foo=")
  }

  @Test
  fun testTypeAttrWithFormsCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0, Angular2TestModule.ANGULAR_FORMS_4_0_0)
    myFixture.configureByFiles("typeAttrWithForms.html", "typeAttrWithForms.ts")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<button <caret>>") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("type")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<input <caret>/>") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("type")
  }

  @Test
  fun testMultiResolve(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureByFiles("multi-resolve.html", "multi-resolve.ts", "package.json")
    myFixture.checkHighlighting()
    val data = mapOf(
      Pair("i<caret>d=", mutableListOf("id", "id: /*c1*/ string")),
      Pair("[i<caret>d]=", mutableListOf("""
        |/**
        |     * The **`id`** property of the Element interface represents the element's identifier, reflecting the id global attribute.
        |     *
        |     * [MDN Reference](https://developer.mozilla.org/docs/Web/API/Element/id)
        |     */
        |    id: string
        """.trimMargin(), "id: /*c1*/ string")),
      Pair("[attr.i<caret>d]=", listOf("id")),
      Pair("b<caret>ar=", mutableListOf("bar: /*c1*/ number", "bar: /*c2*/ number")),
      Pair("[b<caret>ar]=", mutableListOf("bar: /*c1*/ number", "bar: /*c2*/ number")),
      Pair("bo<caret>o=", mutableListOf("boo: /*c1*/ number", "boo: /*c2*/ string")),
      Pair("[b<caret>oo]=", mutableListOf("boo: /*c1*/ number", "boo: /*c2*/ string"))
    )
    for ((location, value) in data) {
      assertThat(runReadActionBlocking {
        myFixture.multiResolveSymbolReference(location)
          .filterIsInstance<PolySymbol>()
          .map {
            if (it is PsiLinkedPolySymbol) {
              val source = it.linkedElement
              when {
                source == null -> "<null>"
                source.getText() != null -> source.getText()
                else -> source.getParent().getText()
              }
            }
            else {
              it.name
            }
          }
          .sorted()
      }).hasSameElementsAs(ContainerUtil.sorted(value))
    }
  }

  @Test
  fun testNgTemplateOutletCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ng-template-outlet-test.html", "ng_template_outlet.ts", "ng_if.ts", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsAll(mutableListOf("*ngIf", "*ngTemplateOutlet"))
  }

  @Test
  fun testNgContentCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ng-content-completion.html", "package.json")
    myFixture.completeBasic()
    assertEquals(listOf("select", "xml:base", "xml:lang", "xml:space"), myFixture.getLookupElementStrings()!!)
  }

  @Test
  fun testNgContentInspection(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.configureByFiles("ng-content-inspection.html", "package.json")
    myFixture.checkHighlighting()
  }

  @Test
  fun testDirectiveAttributesCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("directive_attrs_completion.ts", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("foo")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("bar", "[bar]", "[foo]", "test", "[test]")
    myFixture.type("foo=\" ")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("bar", "test", "[test]")
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("[bar]", "foo", "[foo]")
  }

  @Test
  fun testSvgAttributes(): Unit = timeoutRunBlocking(1.minutes) {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureByFiles("svg-test.html", "svg-test.ts", "package.json")
    myFixture.checkHighlighting()
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<svg:clipPath id=\"clip\"><caret>") }
    myFixture.type("<svg:circle [attr.")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("cx]", "cy]", "visibility]", "text-rendering]")
  }

  @Test
  fun testInputTypeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_FORMS_4_0_0)
    myFixture.configureByText("input-type.html", "<input type=\"<caret>\"")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("button", "checkbox", "color", "date", "datetime-local", "email", "file", "hidden", "image", "month", "number", "password", "radio", "range", "reset", "search", "submit", "tel", "text", "time", "url", "week")
  }

  @Test
  fun testI18nCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFile("package.json")
    myFixture.configureByText("i18n.html", "<div foo='12' <caret>")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("i18n-")
    myFixture.type("i1-\n")
    assertEquals(listOf("foo"), myFixture.getLookupElementStrings()!!)
    myFixture.type("\n ")
    myFixture.completeBasic()
    // TODO - remove "Absent attribute name" from angular web-types
    //assertDoesntContain(myFixture.getLookupElementStrings()!!, "i18n-");
    assertThat(myFixture.getLookupElementStrings()!!).contains("i18n")
  }

  @Test
  fun testI18nResolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFile("package.json")
    myFixture.configureByText("i18n.html", "<div foo='12' i18n-f<caret>oo>")
    val source = resolveToPolySymbolSource("i18n-f<caret>oo>")
    readAction { assertEquals("foo='12'", source.getText()) }
  }

  @Test
  fun testHammerJS(): Unit = timeoutRunBlocking {
    myFixture.configureByFile("package.json")
    myFixture.configureByText("hammer.html", "<div <caret>")
    myFixture.completeBasic()
    myFixture.type("(")
    assertThat(Angular2TestUtil.renderLookupItems(myFixture, false, true)).contains("(pan) (typeText='HammerInput')", "(panstart) (typeText='HammerInput')", "(pinch) (typeText='HammerInput')", "(tap) (typeText='HammerInput')")
    myFixture.type("pan\n\" on-")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("pan")
    assertThat(myFixture.getLookupElementStrings()!!).contains("panstart", "pinch", "tap")
    myFixture.type("pansta\n")
    myFixture.checkResult("<div (pan)=\"\" on-panstart=\"<caret>\"")
  }

  @Test
  fun testTransitionEvents(): Unit = timeoutRunBlocking {
    myFixture.configureByFile("package.json")
    myFixture.configureByText("test.html", "<div (tr<caret>")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("(transitionend)", "(transitionstart)")
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureByText("test.html",
                              "<div (transitionend)='<error descr=\"Unresolved function or method call()\">call</error>(\$event)'></div>")
    myFixture.checkHighlighting()
  }

  @Test
  fun testCdkDirectivesCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CDK_14_2_0)
    myFixture.configureByFile(PlatformTestUtil.getTestName(testMethodName, true) + ".html")
    myFixture.completeBasic()
    myFixture.checkListByFile(myFixture.renderLookupItems(true, true), PlatformTestUtil.getTestName(testMethodName, true) + ".expected.txt", false)
  }

  @Test
  fun testStyleUnitCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("package.json")
    withContext(Dispatchers.EDT) { doCompletionItemsTest(myFixture, "styleUnitCompletion.html", false, false) }
  }
}
