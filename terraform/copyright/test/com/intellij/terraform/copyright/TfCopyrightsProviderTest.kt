// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.terraform.copyright

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.junit5.TestApplication
import com.maddyhome.idea.copyright.CopyrightProfile
import com.maddyhome.idea.copyright.psi.UpdateCopyrightFactory
import org.intellij.terraform.config.TerraformFileType
import org.intellij.terraform.opentofu.OpenTofuFileType
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource

@TestApplication
@ParameterizedClass(name = "{0}")
@MethodSource("testData")
internal class TfCopyrightsProviderTest(private val fileType: LanguageFileType) {
  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private lateinit var testName: String

  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testName = PlatformTestUtil.getTestName(testInfo.testMethod.get().name, true)
  }

  @Test
  fun testEmptyFile() {
    checkCopyright(
      """
      """.trimIndent(),
      """
        # Copyright 2000-2025 JetBrains s.r.o. and contributors.
        # Use of this source code is governed by the Apache 2.0 license.
        
        
      """.trimIndent()
    )
  }

  @Test
  fun testLineComment() {
    checkCopyright(
      """
        resource "null_resource" "example" {
        }
      """.trimIndent(),
      """
        # Copyright 2000-2025 JetBrains s.r.o. and contributors.
        # Use of this source code is governed by the Apache 2.0 license.

        resource "null_resource" "example" {
        }
      """.trimIndent()
    )
  }

  @Test
  fun testFileWithComment() {
    checkCopyright(
      """
        # Some serious comment

        terraform {
          required_version = "1.8.0"
          required_providers {
            aws = {
              source  = "hashicorp/aws"
              version = "5.99.1"
            }
          }
        }
      """.trimIndent(),
      """
        # Copyright 2000-2025 JetBrains s.r.o. and contributors.
        # Use of this source code is governed by the Apache 2.0 license.

        # Some serious comment

        terraform {
          required_version = "1.8.0"
          required_providers {
            aws = {
              source  = "hashicorp/aws"
              version = "5.99.1"
            }
          }
        }
      """.trimIndent()
    )
  }

  @Test
  fun testOutdatedVersion() {
    checkCopyright(
      """
        # Copyright 2000-2023 JetBrains s.r.o. and contributors.
        # Use of this source code is governed by the Apache 2.0 license.

        resource "aws_instance" "test" {
          id = "some_id"
        }
      """.trimIndent(),
      """
        # Copyright 2000-2025 JetBrains s.r.o. and contributors.
        # Use of this source code is governed by the Apache 2.0 license.

        resource "aws_instance" "test" {
          id = "some_id"
        }
      """.trimIndent()
    )
  }

  private fun checkCopyright(before: String, after: String) {
    myFixture.configureByText("$testName.${fileType.defaultExtension}", before)

    val profile = CopyrightProfile()
    profile.notice = "Copyright 2000-2025 JetBrains s.r.o. and contributors.\nUse of this source code is governed by the Apache 2.0 license."

    val updateCopyright = runReadActionBlocking {
      UpdateCopyrightFactory.createUpdateCopyright(myFixture.project, myFixture.module, myFixture.file, profile)
    }
    assertNotNull(updateCopyright)

    runReadActionBlocking { updateCopyright?.prepare() }
    updateCopyright?.complete()
    myFixture.checkResult(after)
  }

  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()

    @JvmStatic
    fun testData(): List<LanguageFileType> = listOf(TerraformFileType, OpenTofuFileType)
  }
}
