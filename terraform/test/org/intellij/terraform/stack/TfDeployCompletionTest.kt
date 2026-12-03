// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.stack

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.codeinsight.TfConfigCompletionTest.Companion.assertNoTfRootBlocks
import org.intellij.terraform.config.hclCompletionFixture
import org.intellij.terraform.hcl.HCLLanguage
import org.intellij.terraform.stack.TfComponentCompletionTest.Companion.assertNoTfComponentBlocks
import org.intellij.terraform.stack.deployment.TF_DEPLOY_EXTENSION
import org.intellij.terraform.stack.deployment.TfDeployRootBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoStackBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoTerragruntBlocks
import org.intellij.terraform.terragrunt.doAutoInsertCompletionTest
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
internal class TfDeployCompletionTest {
  private val completion by hclCompletionFixture(projectFixture, "example.$TF_DEPLOY_EXTENSION", HCLLanguage)

  @Test
  fun testTfDeployRootBlocksCompletion() {
    completion.doBasicCompletionTest("<caret> ", TfDeployBlockKeywords)
    completion.doBasicCompletionTest("<caret> {}", TfDeployBlockKeywords)
    completion.doBasicCompletionTest("""
      deployment "some_deploy" {
        inputs = {}
      }
      <caret>
    """.trimIndent(), TfDeployBlockKeywords)
    completion.doBasicCompletionTest("""
      deployment "some_deploy" {
        inputs = {}
      }
      <caret> {}
    """.trimIndent(), TfDeployBlockKeywords)
  }

  @Test
  fun testAllowedRootBlocksInTfDeploy() {
    val file = completion.fixture.configureByText(completion.fileName, "<caret>")
    val completionVariants = completion.fixture.getCompletionVariants(file.virtualFile.name).orEmpty()
    assertThat(completionVariants).isNotEmpty()

    val fileExtension = TF_DEPLOY_EXTENSION
    val commonRootBlocks = listOf("locals")
    assertNoTfRootBlocks(fileExtension, completionVariants, commonRootBlocks)
    assertNoTfComponentBlocks(fileExtension, completionVariants, commonRootBlocks)

    assertNoTerragruntBlocks(fileExtension, completionVariants, commonRootBlocks)
    assertNoStackBlocks(fileExtension, completionVariants, commonRootBlocks)
  }

  @Test
  fun testAutoInsertCompletion() {
    doAutoInsertCompletionTest(completion.fixture, completion.fileName, "iden<caret>", """
      identity_token "" {
        audience = []
      }
    """.trimIndent())

    doAutoInsertCompletionTest(completion.fixture, completion.fileName, "deployment_auto<caret>", """
      deployment_auto_approve "" {
        check {
          condition = false
          reason    = ""
        }
      }
    """.trimIndent())
  }

  @Test
  fun testPropertiesCompletion() {
    completion.doBasicCompletionTest("""
      deployment "test" {
        inputs = {}
        de<caret>
      }
    """.trimIndent(), 2, "destroy", "deployment_group")

    completion.doBasicCompletionTest("""
      upstream_input "" {
        source = ""
        <caret> = ""
      }
    """.trimIndent(), 1, "type")

    completion.doBasicCompletionTest("deployment_auto_approve \"test\" { check { <caret> } }", 2, "condition", "reason")
  }

  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()

    val TfDeployBlockKeywords: List<String> = TfDeployRootBlocks.map { it.name }

    fun assertNoTfDeployBlocks(
      fileExtension: String,
      completionVariants: List<String>,
      commonRootBlocks: List<String> = listOf("locals"),
    ) {
      val unexpectedBlocks = TfDeployBlockKeywords.filter { it in completionVariants && it !in commonRootBlocks }
      assertTrue(
        unexpectedBlocks.isEmpty(),
        "These Tf Deploy-only root blocks should not appear in $fileExtension file: $unexpectedBlocks"
      )
    }
  }
}
