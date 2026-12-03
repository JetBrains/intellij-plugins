// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.openapi.application.EDT
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.checkListByFile
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.polySymbols.testFramework.renderLookupItems
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.util.streamex.StreamEx
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2SvgTest {
  companion object {
  }

  private val projectFixture = codeInsightProjectFixture()

  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/svg"
  }

  @Test
  fun testHighlighting(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0, Angular2TestModule.ANGULAR_CORE_4_0_0)
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureByFiles("svg-highlighting.component.svg", "svg-highlighting.component.ts")
    myFixture.checkHighlighting()
  }

  @Test
  fun testCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0, Angular2TestModule.ANGULAR_CORE_4_0_0)
    myFixture.configureByFiles("svg-completion.component.svg", "svg-completion.component.ts")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<<caret>paths></paths>") }
    myFixture.completeBasic()
    myFixture.checkListByFile(myFixture.renderLookupItems(true, true), "svg-completion.component.txt", false)
  }

  @Test
  fun testExpressionsCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0, Angular2TestModule.ANGULAR_CORE_4_0_0)
    myFixture.copyDirectoryToProject(".", ".")
    myFixture.configureByFiles("svg-completion.component.svg", "svg-completion.component.ts")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("{{<caret>item.height}}") }
    myFixture.completeBasic()
    assertEquals(StreamEx.of(
      "\$any (typeText='any'; priority=4.0; bold)",
      "height (typeText='number'; priority=101.0; bold)",
      "item (typeText=null; priority=101.0; bold)",
      "items (typeText=null; priority=101.0; bold)"
    ).sorted().toList(),
                 ContainerUtil.sorted(Angular2TestUtil.renderLookupItems(myFixture, true, true, true)))
  }

  @Test
  fun testExpressionsCompletion2(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_COMMON_4_0_0, Angular2TestModule.ANGULAR_CORE_4_0_0)
    myFixture.copyDirectoryToProject(".", ".")
    myFixture.configureByFiles("svg-completion.component.svg", "svg-completion.component.ts")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("{{item.<caret>height}}") }
    myFixture.completeBasic()
    assertEquals(listOf(
      "foo (typeText='string'; priority=101.0; bold)",
      "width (typeText='number'; priority=101.0; bold)",
    ).sorted(), Angular2TestUtil.renderLookupItems(myFixture, true, true, false).sorted())
  }
}
