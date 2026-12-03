// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.codeinsight

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.psi.util.childrenOfType
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.config.patterns.TfPsiPatterns
import org.intellij.terraform.config.tfCompletionFixture
import org.intellij.terraform.hcl.psi.HCLBlock
import org.intellij.terraform.hcl.psi.HCLDefinedMethodExpression
import org.intellij.terraform.hcl.psi.getNameElementUnquoted
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
internal class TfProviderDefinedFunctionsTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val completion by tfCompletionFixture(projectFixture)

  @Test
  fun testProviderDefinedFunctionsCompletion() {
    completion.doBasicCompletionTest(
      """
        resource "kubernetes_manifest" "example" {
          manifest = manifest_d<caret>
        }
      """.trimIndent(), 4,
      "provider::kubectl::manifest_decode", "provider::kubectl::manifest_decode_multi",
      "provider::kubernetes::manifest_decode", "provider::kubernetes::manifest_decode_multi"
    )

    completion.doBasicCompletionTest(
      """
        locals {
          tfvars = decode_tf<caret>
        }
        """.trimIndent(), 1, "provider::terraform::decode_tfvars"
    )
  }

  @Test
  fun testTypeOfProviderDefinedFunctions() {
    completion.doBasicCompletionTest(
      """
        resource "aws_ecr_repository" "hashicups" {
          name = "hashicups"
        
          image_scanning_configuration {
            scan_on_push = true
          }
        }
        
        output "hashicups_ecr_repository_account_id" {
          value = provider::aws::arn_parse(aws_ecr_repository.hashicups.arn).<caret>
        }
        """.trimIndent(), 0
    )

    completion.doBasicCompletionTest(
      """
        output "example" {
          value = provider::aws::trim_iam_role_path("arn:aws:iam::444455556666:role/with/path/example").<caret>
        }
        """.trimIndent(), 0
    )
  }

  @Test
  fun testIncorrectProviderDefinedFunction() {
    completion.fixture.configureByText("main.tf", getIncorrectProviderFunctionText())
    val file = completion.fixture.file
    assertNotNull(file)

    val outputBlocks = runReadActionBlocking { file.childrenOfType<HCLBlock>().filter { TfPsiPatterns.OutputRootBlock.accepts(it) } }
    assertEquals(1, outputBlocks.size)
    val providerFunction = outputBlocks.first().`object`?.findProperty("value")?.value
    assertTrue(providerFunction is HCLDefinedMethodExpression)

    val resourceBlocks = runReadActionBlocking { file.childrenOfType<HCLBlock>().filter { TfPsiPatterns.ResourceRootBlock.accepts(it) } }
    assertEquals(1, resourceBlocks.size)
    runReadActionBlocking { assertEquals("aws_instance", resourceBlocks.first().getNameElementUnquoted(1)) }

    completion.fixture.configureByText("main.tf", getIncorrectProviderFunctionText(withHighlightingTag = true))
    completion.fixture.checkHighlighting(true, false, true)
  }

  private fun getIncorrectProviderFunctionText(withHighlightingTag: Boolean = false): String {
    val providerFunctionText = if (withHighlightingTag) "<error descr=\"Expected keyword 'provider' at the beginning of the provider-defined function\">provide</error>" else "provide"
    return """
      output "example" {
        value = ${providerFunctionText}::aws::arn_build("aws", "iam", "", "444455556666", "role/example")
      }

      resource "aws_instance" "example" {
        ami           = "ami-123456"
        instance_type = "t2.micro"
      }
    """.trimIndent()
  }
}