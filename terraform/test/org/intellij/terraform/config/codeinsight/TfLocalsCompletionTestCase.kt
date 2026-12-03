// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.codeinsight

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.config.tfCompletionFixture
import org.junit.jupiter.api.Test

@TestApplication
internal class TfLocalsCompletionTestCase {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val completion by tfCompletionFixture(projectFixture)

  @Test
  fun testLocalsBlockAdvised() {
    completion.doBasicCompletionTest("<caret>", "locals")
    completion.doBasicCompletionTest("l<caret>", "locals")
  }

  @Test
  fun testNothingShowedInLocals() {
    completion.doBasicCompletionTest("locals{<caret>}", 0)
  }
}