// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.refactoring

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.PathManager
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.common.timeoutRunBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class TfRenameHandlerTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  @Test
  fun testRenameResource(): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      myFixture.testRenameUsingHandler("resource.tf", "resource_after.tf", "new_name")
    }
  }

  @Test
  fun testRenameDataSource(): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      myFixture.testRenameUsingHandler("datasource.tf", "datasource_after.tf", "new_role")
    }
  }

  @Test
  fun testRenameLocalVariable(): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      myFixture.testRenameUsingHandler("local.tf", "local_after.tf", "new_local")
    }
  }

  @Test
  fun testRenameReservedWord() {
    assertThatThrownBy {
      myFixture.testRenameUsingHandler("reserved_word.tf", "reserved_word_after.tf", "new_name")
    }.isInstanceOf(AssertionError::class.java).hasMessageContaining("No handler for this context")
  }

  private fun getTestDataPath(): String {
    return PathManager.getHomePath() + "/contrib/terraform/test-data/terraform/refactoring"
  }
}
