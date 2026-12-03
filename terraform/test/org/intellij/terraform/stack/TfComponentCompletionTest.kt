// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.stack

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.HclCompletionFixture.Matcher
import org.intellij.terraform.config.codeinsight.COMPLETION_VARIANTS_LIMIT
import org.intellij.terraform.config.codeinsight.TfConfigCompletionTest
import org.intellij.terraform.config.codeinsight.TfConfigCompletionTest.Companion.assertNoTfRootBlocks
import org.intellij.terraform.config.hclCompletionFixture
import org.intellij.terraform.config.model.ProviderType
import org.intellij.terraform.hcl.HCLLanguage
import org.intellij.terraform.stack.TfDeployCompletionTest.Companion.assertNoTfDeployBlocks
import org.intellij.terraform.stack.component.TF_COMPONENT_EXTENSION
import org.intellij.terraform.stack.component.TfComponentRootBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoStackBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoTerragruntBlocks
import org.intellij.terraform.terragrunt.doAutoInsertCompletionTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
@RegistryKey(key = "ide.completion.variant.limit", value = "$COMPLETION_VARIANTS_LIMIT")
internal class TfComponentCompletionTest {
  private val completion by hclCompletionFixture(projectFixture, "test.$TF_COMPONENT_EXTENSION", HCLLanguage)

  @Test
  fun testKeywordsCompletionInArray() {
    completion.doBasicCompletionTest("""
      component "test_component" {
        some_array_property = [<caret>]
      }
    """.trimIndent(), "null", "true", "false")

    completion.doBasicCompletionTest("""
      component "test_component" {
        some_array_property = [component.some_component, <caret>]
      }
    """.trimIndent(), "null", "true", "false")
  }

  @Test
  fun testTfComponentRootBlocksCompletion() {
    completion.doBasicCompletionTest("<caret> ", TfComponentBlockKeywords)
    completion.doBasicCompletionTest("<caret> {}", TfComponentBlockKeywords)
    completion.doBasicCompletionTest("locals {}\n<caret> ", TfComponentBlockKeywords)
    completion.doBasicCompletionTest("locals {}\n<caret> {}", TfComponentBlockKeywords)
  }

  @Test
  fun testAllowedRootBlocksInTfComponent() {
    val file = completion.fixture.configureByText(completion.fileName, "<caret>")
    val completionVariants = completion.fixture.getCompletionVariants(file.virtualFile.name).orEmpty()
    assertThat(completionVariants).isNotEmpty()

    val fileExtension = TF_COMPONENT_EXTENSION
    assertNoTfRootBlocks(fileExtension, completionVariants, listOf("provider", "locals", "output", "removed", "variable"))
    assertNoTfDeployBlocks(fileExtension, completionVariants)

    assertNoTerragruntBlocks(fileExtension, completionVariants, listOf("provider", "locals"))
    assertNoStackBlocks(fileExtension, completionVariants, listOf("locals", "stack"))
  }

  @Test
  fun testAutoInsertCompletion() {
    doAutoInsertCompletionTest(completion.fixture, completion.fileName, "remo<caret>", """
      removed {
        from   = ""
        providers = {}
        source = ""
      }
    """.trimIndent())

    doAutoInsertCompletionTest(completion.fixture, completion.fileName, "var", """
      variable "" {
        type = ""
      }
    """.trimIndent())
  }

  @Test
  fun testPropertiesCompletion() {
    completion.doBasicCompletionTest("component \"component1\" { <caret> }", 6,
                          "source", "version", "inputs", "providers", "depends_on", "for_each")

    completion.doBasicCompletionTest("output \"test1\" { <caret> }", Matcher.and(
      Matcher.all("type", "value", "description", "sensitive", "ephemeral"),
      Matcher.not("precondition"))
    )

    completion.doBasicCompletionTest("""
      provider "aws" "main" {
        for_each = var.regions
        <caret>
      }
    """.trimIndent(), "config")
  }

  @Test
  fun testRequiredProvidersCompletion() {
    val matcher = completion.getPartialMatcher(TfConfigCompletionTest.collectBundledProviders())
    completion.doBasicCompletionTest("required_providers { <caret> }", matcher)
    completion.doBasicCompletionTest("""
      required_providers {
        <caret>
      }
    """.trimIndent(), "aws", "azurerm", "google", "kubernetes", "alicloud", "oci")

    // Properties of required_provider completion
    completion.doBasicCompletionTest("""
      required_providers {
        kubernetes = {
          <caret>
        }
      }
    """.trimIndent(), Matcher.and(Matcher.all("source", "version"), Matcher.not("configuration_aliases")))
    completion.doBasicCompletionTest("""
      required_providers {
        kubernetes = {
          source = "hashicorp/kubernetes"
          <caret>
        }
      }
    """.trimIndent(), 1, "version")
  }

  @Test
  fun testComponentInputsCompletion() {
    completion.fixture.addFileToProject("aws-eks-fargate/variables.tf", """
      variable "vpc_id" {
        type = string
      }
      variable "kubernetes_version" {
        type = string
      }
      variable "tfc_hostname" {
        type    = string
        default = "https://app.terraform.io"
      }
      variable "tfc_kubernetes_audience" {
        type = string
      }
    """.trimIndent())

    completion.doBasicCompletionTest("""
      component "eks" {
        source = "./aws-eks-fargate"
        inputs = {
          <caret>
        }
      }
    """.trimIndent(), "vpc_id", "kubernetes_version", "tfc_hostname", "tfc_kubernetes_audience")
    completion.doBasicCompletionTest("""
      component "eks" {
        source = "./aws-eks-fargate"
        inputs = {
          tfc_hostname = var.tfc_hostname
          t<caret>
        }
      }
    """.trimIndent(), "tfc_kubernetes_audience", "kubernetes_version")
  }

  @Test
  fun testInputsCompletionInStack() {
    completion.fixture.addFileToProject("aws-eks-addon/main.tf", """
      locals {
        tags = {
          Blueprint = var.cluster_name
        }
      }

      variable "vpc_id" {
        type    = string
      }
      variable "cluster_name" {
        type    = string
      }
      variable "cluster_endpoint" {
        type    = string
      }
    """.trimIndent())

    completion.doBasicCompletionTest("""
      stack "test" {
        inputs = { <caret> }
        source  = "./aws-eks-addon"
      }
    """.trimIndent(), "vpc_id", "cluster_name", "cluster_endpoint")
  }

  @Test
  fun testComponentProvidersCompletion() {
    completion.fixture.addFileToProject("aws-vpc/providers.tf", """
      terraform {
        required_providers {
          aws = {
            source  = "hashicorp/aws"
            version = "~> 5.0"
          }
          kubernetes = {
            source  = "hashicorp/kubernetes"
            version = "2.38.0"
          }
        }
      }
    """.trimIndent())

    completion.doBasicCompletionTest("""
      component "vpc" {
        source = "./aws-vpc"
        providers = { <caret> }
      }
    """.trimIndent(), "aws", "kubernetes")
    completion.doBasicCompletionTest("""
      component "vpc" {
        source = "./aws-vpc"
        providers = {
          aws = provider.aws.configurations[each.value]
          <caret>
        }
      }
    """.trimIndent(), "kubernetes")
  }

  @Test
  fun testProviderTypeCompletion() {
    val providers = completion.getPartialMatcher(TfConfigCompletionTest.collectBundledProviders())

    completion.doBasicCompletionTest("provider <caret>", providers)
    completion.doBasicCompletionTest("provider <caret> {}", providers)
    completion.doBasicCompletionTest("provider <caret> \"some_name\" {}", providers)
    completion.doBasicCompletionTest("provider \"<caret>\" \"test_name\" {}", providers)
  }

  @Test
  fun testNonOfficialProvidersCompletion() {
    completion.fixture.configureByText(completion.fileName, """provider "kubernet<caret>" """.trimIndent())
    val lookupElements = completion.fixture.complete(CompletionType.BASIC, 2)

    val lookupStrings = lookupElements.map { element ->
      val providerType = element.`object` as ProviderType
      "${providerType.type} ${providerType.fullName} ${providerType.version}"
    }.toList()
    assertEquals(
      listOf("kubernetes bgcorreia/kubernetes 1.12.4", "kubernetes hashicorp/kubernetes 3.5.0", "kubernetes sdb-cloud-ops/kubernetes 3.0.3"),
      lookupStrings
    )
  }

  @Test
  fun testProviderConfigCompletion() {
    completion.doBasicCompletionTest("""
      provider "aws" "this" {
        config {
          <caret>
        }
      }
    """.trimIndent(), "region", "assume_role_with_web_identity", "default_tags")

    completion.doBasicCompletionTest("""
      provider "vault" "test" {
        config {
          address = "some_address"
          tok<caret>
        }
      }
    """.trimIndent(), "auth_login_token_file", "token", "token_name", "set_namespace_from_token", "skip_child_token")
  }

  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()

    val TfComponentBlockKeywords: List<String> = TfComponentRootBlocks.map { it.name }

    fun assertNoTfComponentBlocks(
      fileExtension: String,
      completionVariants: List<String>,
      commonRootBlocks: List<String> = emptyList(),
    ) {
      val unexpectedBlocks = TfComponentBlockKeywords.filter { it in completionVariants && it !in commonRootBlocks }
      assertTrue(
        unexpectedBlocks.isEmpty(),
        "These Tf Component-only root blocks should not appear in $fileExtension file: $unexpectedBlocks"
      )
    }
  }
}