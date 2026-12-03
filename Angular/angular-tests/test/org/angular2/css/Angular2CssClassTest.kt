// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.css

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.css.CssClassSymbol
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.polySymbols.testFramework.resolvePolySymbolReference
import com.intellij.polySymbols.testFramework.resolveReference
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.FileContentUtilCore
import com.intellij.util.containers.ContainerUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.angular2.entities.Angular2EntitiesProvider.getComponent
import org.angular2.lang.html.psi.Angular2HtmlPropertyBinding
import org.angular2.lang.html.psi.PropertyBindingType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2CssClassTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "css/clazz"
  }

  @Test
  fun testExternalReference(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("cssExtRef.ts", "package.json", "css.css")
    val resolve = readAction { myFixture.resolveReference("inDa<caret>Class") }
    assertEquals("css.css", resolve.getContainingFile().getName())
  }

  @Test
  fun testComponentCssFilesAfterReparse(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("package.json")
    val cssFile = myFixture.addFileToProject("comp.css", ".foo {}")
    myFixture.configureByText("comp.ts", """
      import {Component} from '@angular/core';

      @Component({
        selector: 'app-comp',
        template: '<div class="foo"></div>',
        styleUrls: ['./comp.css'],
      })
      export class Comp<caret> {}
    """.trimIndent())
    val component = readAction { getComponent(myFixture.elementAtCaret)!! }
    readAction { assertEquals(listOf(cssFile), component.cssFiles) }
    FileContentUtilCore.reparseFiles(cssFile.virtualFile)
    val cssFiles = readAction { component.cssFiles }
    assertEquals(listOf("comp.css"), cssFiles.map { it.name })
    assertTrue(cssFiles.all { it.isValid })
  }

  @Test
  fun testInternalReference(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("cssIntRef.ts", "package.json")
    readAction { myFixture.resolveReference("inDa<caret>Class") }
  }

  @Test
  fun testInternalReferenceWithHtmlTag(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("cssIntRefHtmlTag.ts", "package.json")
    readAction { myFixture.resolveReference("inDa<caret>Class") }
  }

  @Test
  fun testInternalReferenceExternalTemplate(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("extTemplateRef.html", "extTemplateRef.ts", "package.json")
    readAction { myFixture.resolveReference("inDa<caret>Class") }
  }

  @Test
  fun testInternalReferenceExternalTemplateHtmlTag(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("extTemplateRefHtmlTag.html", "extTemplateRefHtmlTag.ts", "package.json")
    readAction { myFixture.resolveReference("inDa<caret>Class") }
  }

  @Test
  fun testNonCliComplexScopeCodeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("complex.html", "complex.ts", "complex-global.css", "complex-internal.css", "package.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<div class=\"<caret>\">") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("global-class", "inline-class", "simpleNameClass", "internal-class", "ext-html-class")
  }

  @Test
  fun testNewStylePropsCodeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("newStyleProps.html", "newStyleProps.ts", "newStyleProps.css", "package.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<div class=\"<caret>\">") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("styles-no-array-class", "style-url-class")
  }

  @Test
  fun testNonCliComplexScopeCodeCompletionInline(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("complex.ts", "complex-global.css", "complex-internal.css", "package.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<div class=\"<caret>\">") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("global-class", "inline-class", "internal-class", "simpleNameClass", "inline-html-class")
  }

  @Test
  fun testCliComplexScopeCodeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("complex.html", "complex.ts", "complex-global.css", "complex-internal.css",
                               "complex-cli.css", "complex-cli-index.html", "complex-cli-index.css",
                               "angular.json", "package.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<div class=\"<caret>\">") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("cli-class", "inline-class", "internal-class", "ext-html-class", "simpleNameClass", //"index-html-inline-class", - not supported yet
                                      "index-html-link-class")
  }

  @Test
  fun testCliComplexScopeCodeCompletionInline(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("complex.ts", "complex-global.css", "complex-internal.css",
                               "complex-cli.css", "complex-cli-index.html", "complex-cli-index.css",
                               "angular.json", "package.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<div class=\"<caret>\">") }
    myFixture.completeBasic()
    assertEquals(listOf("cli-class",
                        "index-html-link-class",
                        "inline-class",
                        "inline-html-class",
                        "internal-class",  //"index-html-inline-class", - not supported yet
                        "simpleNameClass"),
                 ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
  }

  @Test
  fun testNgClassCodeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngClass.html", "ngClass.css", "package.json")
    for (prefix in mutableListOf("{", "[", "")) {
      withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("=\"$prefix'foo1 b<caret>'") }
      myFixture.completeBasic()
      assertThat(myFixture.getLookupElementStrings()!!).containsOnly("bar", "boo")
    }
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature(", foo1: true<caret>}\"") }
    myFixture.type(",")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("bar", "boo", "foo")
  }

  @Test
  fun testNgClassReferences(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngClass.html", "ngClass.css", "package.json")
    for (prefix in mutableListOf("{", "[", "")) {
      readAction { myFixture.resolvePolySymbolReference("=\"$prefix'fo<caret>o b") }
      readAction { myFixture.resolvePolySymbolReference("=\"$prefix'foo b<caret>ar") }
      //Angular2TestUtil.assertUnresolvedReference("=\"$prefix'f<caret>oo1 ", myFixture, true, true)
      //Angular2TestUtil.assertUnresolvedReference("=\"$prefix'foo1 b<caret>", myFixture, true, true)
    }
    readAction { myFixture.resolvePolySymbolReference(", b<caret>ar: true}\"") }
    //Angular2TestUtil.assertUnresolvedReference(", f<caret>oo1: true}\"", myFixture, true, true)
  }

  @Test
  fun testBoundClassWithSlash(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureByFiles("boundClassWithSlash.html", "boundClassWithSlash.ts", "boundClassWithSlash.css", "package.json")
    myFixture.checkHighlighting()
    val attribute = readAction { myFixture.file.findElementAt(myFixture.caretOffset)!!.parent as Angular2HtmlPropertyBinding }
    assertEquals("[class.left-1/2]", attribute.name)
    assertEquals(PropertyBindingType.CLASS, attribute.bindingType)
    assertEquals("left-1/2", attribute.propertyName)
    val cssClass = readAction { myFixture.resolvePolySymbolReference("[class.left<caret>-1/2]") }
    assertEquals("left-1/2", cssClass.name)
    assertInstanceOf(CssClassSymbol::class.java, cssClass)
  }

  @Test
  fun testBoundClassCodeCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0)
    myFixture.configureByFiles("complex.html", "complex.ts", "complex-global.css", "complex-internal.css",
                               "complex-cli.css", "complex-cli-index.html", "complex-cli-index.css",
                               "angular.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<div class=\"\"<caret>></div>") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("[class.")
    myFixture.type("[class.")
    assertEquals(listOf("cli-class]",
                        "ext-html-class]",
                        "index-html-link-class]",
                        "inline-class]",
                        "internal-class]",
                        "simpleNameClass]"),
                 ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
    myFixture.type("cli\n")
    readAction {
      assertEquals(
        Angular2TestUtil.findOffsetBySignature("[class.cli-class]=\"<caret>\"", myFixture.getFile()),
        myFixture.getCaretOffset())
    }
  }

  @Test
  fun testBoundClassCodeCompletionCanonical(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0)
    myFixture.configureByFiles("complex.html", "complex.ts", "complex-global.css", "complex-internal.css",
                               "complex-cli.css", "complex-cli-index.html", "complex-cli-index.css",
                               "angular.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<div class=\"\"<caret>></div>") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("[class.")
    myFixture.type("bind-")
    assertThat(myFixture.getLookupElementStrings()!!).contains("class.")
    myFixture.type("class.")
    assertEquals(listOf("cli-class",
                        "ext-html-class",
                        "index-html-link-class",
                        "inline-class",
                        "internal-class",
                        "simpleNameClass"),
                 ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
    myFixture.type("cli\n")
    readAction {
      assertEquals(
        Angular2TestUtil.findOffsetBySignature("bind-class.cli-class=\"<caret>\"", myFixture.getFile()),
        myFixture.getCaretOffset())
    }
  }

  @Test
  fun testClassCodeCompletionRun(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_15_1_5)
    myFixture.configureByFiles("complex.html", "complex.ts", "complex-global.css", "complex-internal.css",
                               "complex-cli.css", "complex-cli-index.html", "complex-cli-index.css",
                               "angular.json")
    withContext(Dispatchers.EDT) {
      myFixture.moveToOffsetBySignature("<div class=\"<caret>\">")
      myFixture.completeBasic()
      myFixture.type("indexlc\n")
      myFixture.moveToOffsetBySignature("<div class=\"index-html-link-class\"<caret>>")
      myFixture.type(" ")
      myFixture.completeBasic()
      myFixture.type("cla.\nintecl\ntrue")
      myFixture.moveToOffsetBySignature("[class.internal-class]=\"true\"<caret>>")
      myFixture.type(" ")
      myFixture.completeBasic()
      assertThat(myFixture.getLookupElementStrings()!!).contains("[ngClass]")
      assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("ngClass")
      myFixture.type("ngCl\n")
      PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()
      myFixture.type("{")
      myFixture.completeBasic()
      assertEquals(listOf("cli-class",
                          "ext-html-class",
                          "index-html-link-class",
                          "inline-class",
                          "internal-class",
                          "simpleNameClass"),
                   ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
      myFixture.type("cli\n")
      PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()
      assertEquals(Angular2TestUtil.findOffsetBySignature("'cli-class<caret>'", myFixture.getFile()),
                   myFixture.getCaretOffset())
      myFixture.type("': true, ")
      myFixture.completeBasic()
      assertThat(myFixture.getLookupElementStrings()!!).containsOnly("inline-class", "internal-class", "ext-html-class", "index-html-link-class", "simpleNameClass")
      myFixture.type("simpl\n")
      PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()
      assertEquals(Angular2TestUtil.findOffsetBySignature(" simpleNameClass<caret>", myFixture.getFile()),
                   myFixture.getCaretOffset())
    }
  }
}
