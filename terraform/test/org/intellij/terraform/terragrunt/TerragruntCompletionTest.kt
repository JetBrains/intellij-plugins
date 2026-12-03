// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.terragrunt

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.common.waitUntilAssertSucceeds
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.HclCompletionFixture.Matcher
import org.intellij.terraform.config.codeinsight.TfConfigCompletionTest.Companion.assertNoTfRootBlocks
import org.intellij.terraform.config.hclCompletionFixture
import org.intellij.terraform.hcl.HCLLanguage
import org.intellij.terraform.stack.TfComponentCompletionTest.Companion.assertNoTfComponentBlocks
import org.intellij.terraform.stack.TfDeployCompletionTest.Companion.assertNoTfDeployBlocks
import org.intellij.terraform.terragrunt.codeinsight.TerragruntUnitHelper
import org.intellij.terraform.terragrunt.model.StackRootBlocks
import org.intellij.terraform.terragrunt.model.TerragruntBlocksAndAttributes
import org.intellij.terraform.terragrunt.model.TerragruntFunctions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
internal class TerragruntCompletionTest {
  private val completion by hclCompletionFixture(projectFixture, TERRAGRUNT_MAIN_FILE, HCLLanguage)

  @Test
  fun testTerragruntRootBlocksCompletion() {
    completion.doBasicCompletionTest("<caret> ", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("<caret> {}", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("generate = local.common.generate\n<caret> ", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("generate = local.common.generate\n<caret> {}", TerragruntBlockKeywords)

    completion.doBasicCompletionTest("\"<caret> ", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("\"<caret>\" ", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("generate = local.common.generate\n\"<caret> ", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("generate = local.common.generate\n\"<caret>\" ", TerragruntBlockKeywords)

    completion.doBasicCompletionTest("\"<caret> {}", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("\"<caret>\" {}", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("generate = local.common.generate\n\"<caret> {}", TerragruntBlockKeywords)
    completion.doBasicCompletionTest("generate = local.common.generate\n\"<caret>\" {}", TerragruntBlockKeywords)
  }

  @Test
  fun testKeywordsCompletionInArray() {
    completion.doBasicCompletionTest("""
      terraform {
        include_in_copy = [<caret>]
      }
    """.trimIndent(), "null", "true", "false")
  }

  @Test
  fun testAllowedRootBlocksInTerragrunt() {
    val file = completion.fixture.configureByText("test.terragrunt.hcl", "<caret>")
    val completionVariants = completion.fixture.getCompletionVariants(file.virtualFile.name).orEmpty()
    assertThat(completionVariants).isNotEmpty()

    val fileExtension = completion.fileName
    assertNoTfRootBlocks(fileExtension, completionVariants, listOf("terraform", "locals"))
    assertNoTfComponentBlocks(fileExtension, completionVariants, listOf("locals"))
    assertNoTfDeployBlocks(fileExtension, completionVariants)

    assertNoStackBlocks(fileExtension, completionVariants)
  }

  @Test
  fun testStackRootBlocksCompletion() {
    val file = completion.fixture.configureByText(TERRAGRUNT_STACK_FILE, "<caret>")
    val completionVariants = completion.fixture.getCompletionVariants(file.virtualFile.name).orEmpty()

    assertThat(completionVariants).isNotEmpty()
    assertEquals(3, completionVariants.size)
    assertThat(completionVariants).contains("unit", "stack", "locals")
  }

  @Test
  fun testAutoInsertCompletion() {
    doAutoInsertCompletionTest(completion.fixture, TERRAGRUNT_MAIN_FILE, "incl<caret>", """
      include "" {
        path = ""
      }
    """.trimIndent())
    doAutoInsertCompletionTest(completion.fixture, TERRAGRUNT_MAIN_FILE, "gene<caret>", """
      generate "" {
        contents = ""
        path     = ""
      }
    """.trimIndent()
    )

    // Terragrunt Stack files
    doAutoInsertCompletionTest(completion.fixture, TERRAGRUNT_STACK_FILE, "sta<caret>", """
      stack "" {
        path   = ""
        source = ""
      }
    """.trimIndent())
    doAutoInsertCompletionTest(completion.fixture, TERRAGRUNT_STACK_FILE, "un<caret>", """
      unit "" {
        path   = ""
        source = ""
      }
    """.trimIndent())
  }

  @Test
  fun testPropertiesCompletion() {
    completion.doBasicCompletionTest("terraform { <caret> }", Matcher.and(
      Matcher.all("after_hook", "before_hook", "copy_terraform_lock_file", "error_hook", "exclude_from_copy", "extra_arguments", "include_in_copy", "source"),
      Matcher.not("required_providers"))
    )
    completion.doBasicCompletionTest("""
      terraform {
        extra_arguments {
          arguments = []
          commands = []
          <caret>
        }
      }
    """.trimIndent(), Matcher.and(
      Matcher.all("env_vars", "required_var_files", "optional_var_files"),
      Matcher.not("arguments", "commands"))
    )

    completion.doBasicCompletionTest("""
      remote_state {
        backend = ""
        config = {}
        <caret>
      }
    """.trimIndent(), Matcher.and(
      Matcher.all("generate", "disable_init", "disable_dependency_optimization", "encryption"),
      Matcher.not("backend", "config"))
    )

    // Should be no completion, because unit and stack are allowed in terragrunt.stack.hcl only
    completion.doBasicCompletionTest("unit { <caret> }")
    completion.doBasicCompletionTest("stack { <caret> }", Matcher.not("source", "path"))
  }

  @Test
  fun testStackPropertiesCompletion() {
    val file = completion.fixture.configureByText(TERRAGRUNT_STACK_FILE, "unit \"some_unit\" { <caret> }")
    completion.fixture.testCompletionVariants(file.virtualFile.name, "source", "path", "values", "no_dot_terragrunt_stack", "no_validation")

    val file2 = completion.fixture.configureByText(TERRAGRUNT_STACK_FILE, "errors { <caret> }")
    val completionVariants = completion.fixture.getCompletionVariants(file2.virtualFile.name) ?: emptyList()
    assertThat(completionVariants).isEmpty()
  }

  @Test
  fun testPropertyPredefinedValuesCompletion() {
    completion.doBasicCompletionTest("""
      remote_state {
        disable_init = <caret>
      }
    """.trimIndent(), "true", "false")

    completion.doBasicCompletionTest("""
      include "some_include_block" {
        path           = ""
        merge_strategy = "<caret>"
      }
    """.trimIndent(), Matcher.and(
      Matcher.all("no_merge", "shallow", "deep"),
      Matcher.not("expose"))
    )

    completion.doBasicCompletionTest("""
      generate "gen_block" {
        if_exists = "over<caret>"
      }
    """.trimIndent(), "overwrite", "overwrite_terragrunt")
  }

  @Test
  fun testTerragruntFunctionsCompletion() {
    completion.doBasicCompletionTest("""
      remote_state {
        backend = "s3"
        config = {
          bucket = get_aws<caret>
        }
      }
    """.trimIndent(), "get_aws_account_alias", "get_aws_account_id", "get_aws_caller_identity_arn", "get_aws_caller_identity_user_id")
    val allTerragruntFunctions = TerragruntFunctions.map { it.name }
    completion.doBasicCompletionTest("""
      inputs = {
        caller_arn = <caret>
      }
    """.trimIndent(), completion.getPartialMatcher(allTerragruntFunctions + TerragruntUnitHelper.TerragruntScope))

    completion.doBasicCompletionTest("""
      remote_state {
        backend = "s3"
        config = {
          bucket = <caret>
        }
      }
    """.trimIndent(), Matcher.not(
      "provider::aws::arn_parse", "provider::azurerm::parse_resource_id", "provider::kubernetes::manifest_decode",
      "unit", "stack")
    )
    completion.doBasicCompletionTest("include \"root\" {\n  <caret>path = find_in_parent_folders(\"root.hcl\")\n}", emptyList())
  }

  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()

    val TerragruntBlockKeywords: List<String> = TerragruntBlocksAndAttributes.map { it.name }
    val StackBlockKeywords: List<String> = StackRootBlocks.map { it.literal }

    fun assertNoTerragruntBlocks(
      fileExtension: String,
      completionVariants: List<String>,
      commonRootBlocks: List<String> = emptyList(),
    ) {
      val unexpectedBlocks = TerragruntBlockKeywords.filter { it in completionVariants && it !in commonRootBlocks }
      assertTrue(
        unexpectedBlocks.isEmpty(),
        "These Terragrunt-only root blocks should not appear in $fileExtension file: $unexpectedBlocks"
      )
    }

    fun assertNoStackBlocks(
      fileExtension: String,
      completionVariants: List<String>,
      commonRootBlocks: List<String> = listOf("locals"),
    ) {
      val unexpectedBlocks = StackBlockKeywords.filter { it in completionVariants && it !in commonRootBlocks }
      assertTrue(
        unexpectedBlocks.isEmpty(),
        "These Stack-only root blocks should not appear in $fileExtension file: $unexpectedBlocks"
      )
    }
  }
}

internal fun doAutoInsertCompletionTest(
  myFixture: CodeInsightTestFixture,
  fileName: String,
  textBefore: String,
  textAfter: String,
) {
  myFixture.configureByText(fileName, textBefore)
  val variants = myFixture.completeBasic()
  assertNull(variants)

  timeoutRunBlocking {
    waitUntilAssertSucceeds("Cannot add required properties to the Hcl block") {
      myFixture.checkResult(textAfter)
    }
  }
}