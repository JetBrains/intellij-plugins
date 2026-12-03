// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.inspections

import com.intellij.lang.javascript.inspections.JSOctalIntegerInspection
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.testFramework.ExpectedHighlightingData
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.fixtures.impl.CodeInsightTestFixtureImpl
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestUtil
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2SuppressionsTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "inspections/suppressions"
  }

  @Test
  fun testTemplateSuppressions(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.enableInspections(JSOctalIntegerInspection())
    myFixture.configureByFiles("template.html", "template.after.html", "package.json")
    for (location in mutableListOf("test1", "007", "pipe1")) {
      try {
        withContext(Dispatchers.EDT) {
          myFixture.moveToOffsetBySignature(location[0].toString() + "<caret>" + location.substring(1))
          myFixture.launchAction(myFixture.findSingleIntention("Suppress for expression"))
        }
      }
      catch (err: AssertionError) {
        throw AssertionError("Failed at $location", err)
      }
    }
    for (location in mutableListOf("foo1", "var1")) {
      try {
        withContext(Dispatchers.EDT) {
          myFixture.moveToOffsetBySignature(location[0].toString() + "<caret>" + location.substring(1))
          assertThat(myFixture.filterAvailableIntentions("Suppress for expression")).isNullOrEmpty()
          myFixture.launchAction(myFixture.findSingleIntention("Suppress for tag"))
        }
      }
      catch (err: AssertionError) {
        throw AssertionError("Failed at $location", err)
      }
    }
    val afterFile = myFixture.getTempDirFixture().getFile("template.after.html")!!
    val after = readAction {
      myFixture.getPsiManager().findFile(afterFile)
    }
    val data = ExpectedHighlightingData(
      myFixture.getDocument(after!!), true, true, false)
    data.init()
    (myFixture as CodeInsightTestFixtureImpl).collectAndCheckHighlighting(data)
  }
}
