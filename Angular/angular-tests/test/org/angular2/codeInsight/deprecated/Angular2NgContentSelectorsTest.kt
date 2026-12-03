// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.codeInspection.htmlInspections.HtmlUnknownAttributeInspection
import com.intellij.codeInspection.htmlInspections.HtmlUnknownTagInspection
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.resolvePolySymbolReference
import com.intellij.polySymbols.testFramework.resolveReference
import com.intellij.psi.html.HtmlTag
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2TestUtil
import org.angular2.inspections.AngularUndefinedBindingInspection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2NgContentSelectorsTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/ngContentSelectors"
  }

  @Test
  fun testHighlightingSource(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("highlighting.html", "component.ts", "package.json")
    doTestHighlighting()
  }

  @Test
  fun testHighlightingPureIvy(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("node_modules/ivy-lib", "node_modules/ivy-lib")
    myFixture.configureByFiles("highlighting.html", "package.json")
    doTestHighlighting()
  }

  @Test
  fun testHighlightingMixedIvy(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("node_modules/mixed-lib", "node_modules/mixed-lib")
    myFixture.configureByFiles("highlighting.html", "package.json")
    doTestHighlighting()
  }

  @Test
  fun testHighlightingMetadata(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("node_modules/metadata-lib", "node_modules/metadata-lib")
    myFixture.configureByFiles("highlighting.html", "package.json")
    doTestHighlighting()
  }

  private fun doTestHighlighting() {
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                HtmlUnknownTagInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.checkHighlighting()
  }

  @Test
  fun testResolutionSource(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("resolution.html", "component.ts", "package.json")
    for (test in listOf(
      Pair("<div b<caret>ar", "foo,[bar]"),
      Pair("<div f<caret>oo", "div[foo]"),
      Pair("<span g<caret>oo", ":not([goo])")
    )) {
      try {
        assertEquals(test.second, readAction { myFixture.resolvePolySymbolReference(test.first).psiContext!!.getText() })
      }
      catch (error: AssertionError) {
        throw AssertionError("Failed with signature: " + test.first, error)
      }
    }
    readAction { assertInstanceOf(HtmlTag::class.java, myFixture.resolveReference("<fo<caret>o a>")) }
    readAction { assertInstanceOf(HtmlTag::class.java, myFixture.resolveReference("<go<caret>o")) }
    readAction { Angular2TestUtil.assertUnresolvedReference("<span f<caret>oo", myFixture) }
  }
}
