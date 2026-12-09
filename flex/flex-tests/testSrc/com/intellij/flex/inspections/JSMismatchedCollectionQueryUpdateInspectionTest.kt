// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.inspections

import com.intellij.flex.util.FlexTestUtils
import com.intellij.lang.javascript.inspections.JSMismatchedCollectionQueryUpdateInspection
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class JSMismatchedCollectionQueryUpdateInspectionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
    myFixture.enableInspections(JSMismatchedCollectionQueryUpdateInspection())
  }

  private fun getTestDataPath(): String {
    return FlexTestUtils.getTestDataPath("/global_inspections/JSMismatchedCollectionQueryUpdate")
  }

  @Test
  fun testBasicActionScript() {
    myFixture.testHighlighting(true, false, false, "basicActionScript.as")
  }
}
