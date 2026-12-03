// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.hcl.codeinsight

import com.intellij.openapi.util.text.StringUtil
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.IdeaTestExecutionPolicy
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.TfTestUtils
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo

@TestApplication
internal class HCLLiteralAnnotatorTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private lateinit var testMethodName: String

  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testMethodName = testInfo.testMethod.get().name
    myFixture.setTestDataPath(getBasePath())
  }

  private fun getBasePath(): String {
    return TfTestUtils.getTestDataPath() + "/terraform/annotator/"
  }

  @Test
  fun testNumbers() {
    doTestHighlighting()
  }

  @Test
  fun testMethodCalls() {
    doTestHighlighting()
  }

  @Test
  fun testForEllipsis() {
    doTestHighlighting()
  }

  @Test
  fun testHCL1StringKeys() {
    doTestHighlighting(isTfFile = true)
  }

  @Test
  fun test324() {
    doTestHighlighting(isTfFile = true)
  }

  @Test
  fun testProviderFunction() {
    doTestHighlighting(isTfFile = true)
  }

  private fun doTestHighlighting(
    checkInfo: Boolean = false,
    checkWeakWarning: Boolean = true,
    checkWarning: Boolean = true,
    isTfFile: Boolean = false,
  ) {
    myFixture.testHighlighting(checkWarning, checkInfo, checkWeakWarning, PlatformTestUtil.getTestName(testMethodName, false) + "." + if (isTfFile) "tf" else "hcl")
  }
}
