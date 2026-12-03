// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.codeInsight.hints.settings.ParameterNameHintsSettings
import com.intellij.codeInsight.hints.settings.ParameterNameHintsSettings.Companion.getInstance
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2TestUtil
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo

@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2ParameterHintsTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)
  private lateinit var testMethodName: String

  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testMethodName = testInfo.testMethod.get().name
    myFixture.testDataPath = getTestDataPath()
  }

  @Throws(Exception::class)
  @AfterEach
  fun tearDown() {
    val def = ParameterNameHintsSettings()
    getInstance().loadState(def.getState())
  }

  fun doTest() {
    val testName = PlatformTestUtil.getTestName(testMethodName, false)
    myFixture.configureByFiles("$testName.html", "$testName.ts", "package.json")
    myFixture.testInlays()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "parameterHints"
  }

  @Test
  fun testParameterHintsInHtml() {
    doTest()
  }
}
