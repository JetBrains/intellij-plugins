// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.test

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.HclCompletionFixture.Matcher
import org.intellij.terraform.config.codeinsight.TfConfigCompletionTest
import org.intellij.terraform.config.codeinsight.TfConfigCompletionTest.Companion.assertNoTfRootBlocks
import org.intellij.terraform.config.hclCompletionFixture
import org.intellij.terraform.hcl.HCLLanguage
import org.intellij.terraform.stack.TfComponentCompletionTest.Companion.assertNoTfComponentBlocks
import org.intellij.terraform.stack.TfDeployCompletionTest.Companion.assertNoTfDeployBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoStackBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoTerragruntBlocks
import org.intellij.terraform.terragrunt.doAutoInsertCompletionTest
import org.intellij.terraform.test.model.TfTestRootBlocks
import org.junit.jupiter.api.Test

@TestApplication
internal class TfTestCompletionTest {
  private val completion by hclCompletionFixture(projectFixture, "main.$TF_TEST_EXTENSION", HCLLanguage)

  @Test
  fun testRootBlocksCompletion() {
    completion.doBasicCompletionTest("<caret> ", TfTestRootBlockKeywords)
    completion.doBasicCompletionTest("<caret> {}", TfTestRootBlockKeywords)
    completion.doBasicCompletionTest("variables {}\n<caret> ", TfTestRootBlockKeywords)
    completion.doBasicCompletionTest("variables {}\n<caret> {}", TfTestRootBlockKeywords)
  }

  @Test
  fun testAllowedRootBlocksInTfTest() {
    val file = completion.fixture.configureByText(completion.fileName, "<caret>")
    val completionVariants = completion.fixture.getCompletionVariants(file.virtualFile.name).orEmpty()
    assertThat(completionVariants).isNotEmpty()

    val fileExtension = TF_TEST_EXTENSION
    assertNoTfRootBlocks(fileExtension, completionVariants, listOf("provider"))
    assertNoTfComponentBlocks(fileExtension, completionVariants, listOf("provider"))
    assertNoTfDeployBlocks(fileExtension, completionVariants, emptyList())

    assertNoTerragruntBlocks(fileExtension, completionVariants, listOf("provider"))
    assertNoStackBlocks(fileExtension, completionVariants)
  }

  @Test
  fun testAllowedRootBlocksInTfMock() {
    val file = completion.fixture.configureByText("aws.$TF_MOCK_EXTENSION", "<caret>")
    val completionVariants = completion.fixture.getCompletionVariants(file.virtualFile.name).orEmpty()
    assertThat(completionVariants).isNotEmpty()

    assertThat(completionVariants).contains("mock_resource", "mock_data")

    val fileExtension = TF_MOCK_EXTENSION
    assertNoTfRootBlocks(fileExtension, completionVariants)
    assertNoTfComponentBlocks(fileExtension, completionVariants)
    assertNoTfDeployBlocks(fileExtension, completionVariants, emptyList())
  }

  @Test
  fun testAutoInsertCompletion() {
    doAutoInsertCompletionTest(completion.fixture, completion.fileName, "run \"valid_string_concat\" {\n  as<caret>\n}", """
      run "valid_string_concat" {
        assert {
          condition     = false
          error_message = ""
        }
      }
    """.trimIndent())

    doAutoInsertCompletionTest(completion.fixture, completion.fileName, "override_da<caret>", """
      override_data {
        target = ""
      }
    """.trimIndent())
  }

  @Test
  fun testRunBlockPropertiesCompletion() {
    completion.doBasicCompletionTest("""
      run "create_test_infrastructure" {
        <caret>
      }
    """.trimIndent(), "assert", "plan_options", "variables", "module", "providers", "command", "expect_failures", "state_key", "parallel")
    completion.doBasicCompletionTest("""
      run "create_nothing" {
        command = <caret>
      }
    """.trimIndent(), "apply", "plan")
    completion.doBasicCompletionTest("""
      run "create_oidc_provider_only" {
        plan_options { <caret> }
      }
    """.trimIndent(), "mode", "refresh", "replace", "target")

    completion.doBasicCompletionTest("""
      mock_provider "tls" {
        override_during = <caret>
      }
    """.trimIndent(), "apply", "plan")
  }

  @Test
  fun testFunctionCompletionInTfTest() {
    completion.doBasicCompletionTest("""
      run "create_test_infrastructure" {
        assert {
          condition = <caret>
        }
      }
    """.trimIndent(), Matcher.and(Matcher.all("abs", "concat", "length", "provider::aws::arn_parse"),
                                  Matcher.not("var", "path", "module"))
    )
  }

  @Test
  fun testBlockTypeNameCompletion() {
    val providers = completion.getPartialMatcher(TfConfigCompletionTest.collectBundledProviders())
    completion.doBasicCompletionTest("provider <caret>", providers)
    completion.doBasicCompletionTest("mock_provider <caret>", providers)
    completion.doBasicCompletionTest("provider \"<caret>\"", providers)
    completion.doBasicCompletionTest("mock_provider \"<caret>\"", providers)

    completion.doBasicCompletionTest("resource \"aws_s3<caret>\"", "aws_s3_bucket", "aws_s3_access_point", "aws_s3_bucket_acl")
    completion.doBasicCompletionTest("""
      mock_provider "aws" {
        mock_resource "aws_vp<caret>" {
      }  
    """.trimIndent(), "aws_vpc", "aws_vpc_endpoint")

    completion.doBasicCompletionTest("""
      mock_provider "google" {
        mock_data "google_compute<>" { }
      }
    """.trimIndent(), "google_compute_address", "google_compute_disk", "google_compute_image", "google_compute_instance")
  }

  @Test
  fun testProviderPropertiesCompletionInTfTest() {
    completion.doBasicCompletionTest("""
      provider "aws" {
        access_key = "dev-tfstate-backend"
        secret_key = "dev-tfstate-backend"
        <caret>
      }
    """.trimIndent(), Matcher.and(Matcher.all("region", "assume_role", "skip_credentials_validation", "skip_requesting_account_id"),
                                  Matcher.not("access_key", "secret_key"))
    )

    completion.doBasicCompletionTest("""
      provider "aws" {
        endpoints {
          iam = "http://localhost:4566"
          sts = "http://localhost:4566"
          <caret>
        }
      }
    """.trimIndent(), "acm", "amg", "amp")
  }

  @Test
  fun testDefaultsPropertiesCompletion() {
    completion.doBasicCompletionTest("""
      mock_provider "aws" {
        mock_resource "aws_vpc" {
          defaults = {
            id = "vpc-mock00001"
            <caret>
          }
        }     
      }
    }
    """.trimIndent(), Matcher.and(Matcher.all("arn", "cidr_block", "region"),
                                  Matcher.not("id"))
    )

    completion.doBasicCompletionTest("""
      mock_data "azurerm_storage_account" {
        defaults = { primary_web_<caret> }
      }
    """.trimIndent(), "primary_web_host", "primary_web_endpoint", "primary_web_internet_host")
  }

  @Test
  fun testVariablesBlockPropertiesCompletion() {
    addTerraformVariables()

    completion.doBasicCompletionTest("""
      variables {
        <caret>
      }
    """.trimIndent(), "region", "instance_count", "tags")

    completion.doBasicCompletionTest("""
      run "create_test_infrastructure" {
        variables {
          instance_count = 1
          <caret>
        }
      }
    """.trimIndent(), Matcher.and(Matcher.all("region", "tags"), Matcher.not("instance_count", "undeclared")))
  }

  @Test
  fun testVariablesCompletionBasedOnModuleSource() {
    addTerraformVariables()
    addCredentialsModuleVariables()

    completion.doBasicCompletionTest("""
      run "credentials" {
        module {
          source = "./credentials"
        }

        variables {
          <caret>
        }
      }
    """.trimIndent(), Matcher.and(Matcher.all("access_key", "secret_key"),
                                  Matcher.not("region", "instance_count", "tags"))
    )
  }

  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()

    private val TfTestRootBlockKeywords: List<String> = TfTestRootBlocks.map { it.name }
  }

  private fun addTerraformVariables() {
    completion.fixture.addFileToProject("variables.tf", """
      variable "region" {
        type = string
      }
      
      variable "instance_count" {
        type = number
      }

      variable "tags" {
        type = map(string)
      }
    """.trimIndent())
  }

  private fun addCredentialsModuleVariables() {
    completion.fixture.addFileToProject("credentials/variables.tf", """
      variable "access_key" {
        type = string
      }

      variable "secret_key" {
        type = string
      }
    """.trimIndent())
  }
}
