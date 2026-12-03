// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.codeinsight

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.common.waitUntilAssertSucceeds
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.config.tfCompletionFixture
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

@TestApplication
internal class TfBackendCompletionTestCase {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val completion by tfCompletionFixture(projectFixture)

  @Test
  fun testTerraformBlockAdvised() {
    completion.doBasicCompletionTest("<caret>", "terraform")
    completion.doBasicCompletionTest("t<caret>", "terraform")
  }

  @Test
  fun testBackendAllowedInTerraform() {
    completion.doBasicCompletionTest("terraform{<caret>}", "backend")
    completion.doBasicCompletionTest("terraform{backend \"<caret>\" {}}", "s3")
    completion.doBasicCompletionTest("terraform{backend <caret> {}}", "s3")
  }

  @Test
  fun testPropertiesInBackend() {
    completion.doBasicCompletionTest("terraform{backend \"s3\" {<caret>}}", "bucket", "key")
  }

  @Test
  fun testImportBlockCompletion() {
    val textBefore = "im<caret>"
    val textAfter = """
      import {
        id = ""
        to = ""
      }""".trimIndent()

    completion.fixture.configureByText(completion.fileName, textBefore)
    val variants = completion.fixture.completeBasic()
    assertNull(variants)
    timeoutRunBlocking {
      waitUntilAssertSucceeds("Cannot add required properties to the import block") {
        completion.fixture.checkResult(textAfter)
      }
    }
  }


  @Test
  fun testImportToCompletion() {
    completion.doBasicCompletionTest("""
                           import {
                             id = "abcdef"
                             to = aws_instance.<caret>
                           }
                           
                           resource "aws_instance" "a" {}
                           resource "aws_instance" "b" {}
                            """, 2, "a", "b")
  }

}