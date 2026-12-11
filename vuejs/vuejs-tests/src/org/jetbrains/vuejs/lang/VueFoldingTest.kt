// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang

import com.intellij.polySymbols.testFramework.hybridFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test

/**
 * Checks the folding of `.vue` files. A Vue file uses the folding builder of HTML, its base language.
 */
@TestApplication
class VueFoldingTest {
  private val hybrid by hybridFixture("")
  private val myFixture get() = hybrid.fixture

  @Test
  fun testTemplateTags() {
    myFixture.testFolding(getVueTestDataPath() + "/folding/" + hybrid.getTestName(true) + ".vue")
  }
}
