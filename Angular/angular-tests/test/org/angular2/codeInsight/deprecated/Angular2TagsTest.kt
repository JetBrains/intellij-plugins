// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.codeInspection.htmlInspections.HtmlUnknownAttributeInspection
import com.intellij.codeInspection.htmlInspections.HtmlUnknownTagInspection
import com.intellij.lang.typescript.inspections.TypeScriptValidateTypesInspection
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.resolvePolySymbolReference
import com.intellij.psi.css.inspections.invalid.CssInvalidPseudoSelectorInspection
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2TestUtil
import org.angular2.inspections.AngularUndefinedBindingInspection
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2TagsTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/tags"
  }

  @Test
  fun testCustomTagsCompletion20TypeScript(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("custom.html", "custom.after.html", "package.json", "custom.ts")
  }

  @Test
  fun testCustomTagsCompletion20NoNormalize(): Unit = timeoutRunBlocking {
    myFixture.testCompletion(
      "custom_no_normalize.html", "custom_no_normalize.after.html", "package.json",
      "custom_no_normalize.ts")
  }

  @Test
  fun testCustomTagsResolve20TypeScriptComponent(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("custom.after.html", "package.json", "custom.ts")
    val resolve = readAction { myFixture.resolvePolySymbolReference("my-cus<caret>tomer").psiContext }
    assertNotNull(resolve)
    readAction { assertEquals("custom.ts", resolve!!.getContainingFile().getName()) }
    assertEquals("""
                   @Component({
                       selector: 'my-customer',
                       properties: {
                           'id':'dependency'
                       }
                   })
                   """.trimIndent(), readAction { Angular2TestUtil.getDirectiveDefinitionText(resolve) })
  }

  @Test
  fun testCustomTagsResolve20TypeScriptDirective(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("custom.after.html", "package.json", "custom_directive.ts")
    val resolve = readAction { myFixture.resolvePolySymbolReference("my-cus<caret>tomer").psiContext }
    assertNotNull(resolve)
    readAction { assertEquals("custom_directive.ts", resolve!!.getContainingFile().getName()) }
    assertEquals("""
                   @Directive({
                       selector: 'my-customer',
                       properties: {
                           'id':'dependency'
                       }
                   })
                   """.trimIndent(), readAction { Angular2TestUtil.getDirectiveDefinitionText(resolve) })
  }

  @Test
  fun testDeepPseudoSelector(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(CssInvalidPseudoSelectorInspection::class.java)
    myFixture.testHighlighting("deepPseudoSelector.html", "package.json")
  }

  @Test
  fun testCustomSpaceSeparated(): Unit = timeoutRunBlocking {
    val variants = myFixture.getCompletionVariants(
      "customSpaceSeparated.html", "customSpaceSeparated.ts", "package.json")!!
    assertThat(variants).contains("dummy-list", "dummy-nav-list")
  }

  @Test
  fun testInlineTemplateHtmlTags(): Unit = timeoutRunBlocking {
    val variants = myFixture.getCompletionVariants("inline_template.ts", "package.json")!!
    assertThat(variants).contains("a", "img", "my-customer")
  }

  @Test
  fun testNgContainerCompletion20(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("ngContainer.html", "ngContainer.after.html", "package.json")
  }

  @Test
  fun testNgContainerResolve20(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngContainer.after.html", "package.json")
    val offsetBySignature = Angular2TestUtil.findOffsetBySignature("ng-<caret>container", myFixture.getFile())
    val ref = readAction { myFixture.getFile().findReferenceAt(offsetBySignature) }
    assertNotNull(ref)
    val resolve = readAction { ref!!.resolve() }
    assertNotNull(resolve)
    readAction { assertEquals("ngContainer.after.html", resolve!!.getContainingFile().getName()) }
    readAction { assertEquals("<ng-container", Angular2TestUtil.getDirectiveDefinitionText(resolve)) }
  }

  @Test
  fun testNgTemplateCompletion20(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("ngTemplate.html", "ngTemplate.after.html", "package.json")
  }

  @Test
  fun testNgTemplateResolve20(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngTemplate.after.html", "package.json")
    val offsetBySignature = Angular2TestUtil.findOffsetBySignature("ng-<caret>template", myFixture.getFile())
    val ref = readAction { myFixture.getFile().findReferenceAt(offsetBySignature) }
    assertNotNull(ref)
    val resolve = readAction { ref!!.resolve() }
    assertNotNull(resolve)
    readAction { assertEquals("ngTemplate.after.html", resolve!!.getContainingFile().getName()) }
    readAction { assertEquals("<ng-template", Angular2TestUtil.getDirectiveDefinitionText(resolve)) }
  }

  @Test
  fun testNgContentCompletion20(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("ngContent.html", "ngContent.after.html", "package.json")
  }

  @Test
  fun testNgContentResolve20(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngContent.after.html", "package.json")
    val offsetBySignature = Angular2TestUtil.findOffsetBySignature("ng-<caret>content", myFixture.getFile())
    val ref = readAction { myFixture.getFile().findReferenceAt(offsetBySignature) }
    assertNotNull(ref)
    val resolve = readAction { ref!!.resolve() }
    assertNotNull(resolve)
    readAction { assertEquals("ngContent.after.html", resolve!!.getContainingFile().getName()) }
    readAction { assertEquals("<ng-content", Angular2TestUtil.getDirectiveDefinitionText(resolve)) }
  }

  @Test
  fun testNoNormalizedResolve20(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("noNormalized.ts", "package.json")
    val symbol = readAction { myFixture.resolvePolySymbolReference("<app_<caret>hello") }
    assertNotNull(symbol)
  }

  @Test
  fun testTagClassTypes(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(TypeScriptValidateTypesInspection::class.java)
    myFixture.configureByFiles("tagClassTypes.ts", "package.json")
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testHtmlWithDoctype(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java,
                                HtmlUnknownTagInspection::class.java)
    myFixture.configureByFiles("withDoctype.html", "package.json")
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testComponentNavigation(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("component-navigation", ".")
    for (i in 1..4) {
      myFixture.configureFromTempProjectFile("app$i/app/app.component.html")
      val filePath = readAction {
        myFixture.resolvePolySymbolReference("<app-<caret>test>").psiContext!!.getContainingFile()
          .getVirtualFile()
          .getPath()
      }
      assertTrue(filePath.endsWith("/app$i/app/test.component.ts"), "$filePath should have $i")
    }
  }
}
