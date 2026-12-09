// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.inspections

import com.intellij.flex.util.FlexTestUtils
import com.intellij.lang.javascript.JavaScriptBundle
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.sixrr.inspectjs.confusing.PointlessBooleanExpressionJSInspection
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class JSPointlessBooleanExpressionInspectionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
    myFixture.enableInspections(PointlessBooleanExpressionJSInspection())
  }

  private fun getTestDataPath(): String {
    return FlexTestUtils.getTestDataPath("/global_inspections/PointlessBooleanExpression")
  }

  @Test
  fun testSimplifyAS() {
    myFixture.configureByFile("simplifyAS.js2")
    myFixture.checkHighlighting()
    myFixture.launchAction(myFixture.findSingleIntention(JavaScriptBundle.message("simplify.fix")))
    myFixture.checkResultByFile("simplifyAS_after.js2")
  }
}
