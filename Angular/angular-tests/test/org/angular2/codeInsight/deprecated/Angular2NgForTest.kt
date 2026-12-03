// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.lang.javascript.JSDaemonAnalyzerFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertIterableEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2NgForTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/ngFor"
  }

  @Test
  fun testNgFor() {
    val variants = myFixture.getCompletionVariants("NgFor.ts", "ng_for_of.ts", "iterable_differs.ts", "package.json")
    assertNotNull(variants)
    assertThat(variants!!).containsOnly("isPrototypeOf", "propertyIsEnumerable", "valueOf", "is_hidden", "constructor", "created_at", "hasOwnProperty", "updated_at", "toString", "email", "username", "toLocaleString")
  }

  @Test
  fun testNgForInspections() {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureByFiles("NgForInspections.ts", "ng_for_of.ts", "iterable_differs.ts", "package.json")
    myFixture.checkHighlighting()
  }

  @Test
  fun testNgForWithinAttribute() {
    val variants = myFixture.getCompletionVariants(
      "NgForWithinAttribute.ts", "ng_for_of.ts", "iterable_differs.ts", "package.json")
    assertNotNull(variants)
    assertTrue(variants!!.size >= 2)
    assertEquals("created_at", variants[0])
    assertEquals("email", variants[1])
  }

  @Test
  fun testNgForWithinAttributeHTML() {
    val variants = myFixture.getCompletionVariants(
      "NgForWithinAttributeHTML.html", "NgForWithinAttributeHTML.ts", "ng_for_of.ts", "iterable_differs.ts",
      "package.json")
    assertNotNull(variants)
    assertTrue(variants!!.size >= 2)
    assertEquals("created_at", variants[0])
    assertEquals("email", variants[1])
  }

  @Test
  fun testNgForWithPipe() { // WEB-51209
    myFixture.enableInspections(*JSDaemonAnalyzerFixture.configureDefaultLocalInspectionTools().toTypedArray())
    myFixture.configureByFiles("NgForWithPipeHTML.html", "NgForWithPipe.ts", "package.json")
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_13_3_5, Angular2TestModule.ANGULAR_COMMON_13_3_5)
    myFixture.checkHighlighting()
    myFixture.type('.')
    myFixture.complete(CompletionType.BASIC)
    assertIterableEquals(listOf("key (typeText='string')", "value (typeText='any')"), ContainerUtil.getFirstItems(
      Angular2TestUtil.renderLookupItems(myFixture, false, true, true), 2))
  }
}
