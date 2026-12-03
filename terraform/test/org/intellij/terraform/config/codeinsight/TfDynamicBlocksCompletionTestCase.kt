// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.codeinsight

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.config.tfCompletionFixture
import org.junit.jupiter.api.Test

@TestApplication
internal class TfDynamicBlocksCompletionTestCase {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val completion by tfCompletionFixture(projectFixture)

  @Test
  fun testResourceForEachIteratorCompletion() {
    completion.doBasicCompletionTest(
      """
        resource "aws_security_group" "x" {
          dynamic "ingress" {
            for_each = local.admin_locations
            content {
              cidr_blocks = <caret>
            }
          }
        }
      """.trimIndent(), "ingress"
    )

    completion.doBasicCompletionTest(
      """
        resource "aws_security_group" "x" {
          dynamic "ingress" {
            for_each = local.admin_locations
            iterator = location
            content {
              cidr_blocks = <caret>
            }
          }
        }
      """.trimIndent(), "location"
    )

    completion.doBasicCompletionTest(
      """
        resource "aws_security_group" "x" {
          dynamic "ingress" {
            for_each = local.admin_locations
            content {
              cidr_blocks = <caret>aaa.value
            }
          }
        }
      """.trimIndent(), "ingress"
    )

    completion.doBasicCompletionTest(
      """
        resource "aws_security_group" "x" {
          dynamic "ingress" {
            for_each = local.admin_locations
            iterator = location
            content {
              cidr_blocks = <caret>aaa.value
            }
          }
        }
      """.trimIndent(), "location"
    )
  }

  @Test
  fun testResourceSelectFromForEachIteratorCompletion() {
    completion.doBasicCompletionTest(
      """
        resource "aws_security_group" "x" {
          dynamic "ingress" {
            for_each = local.admin_locations
            content {
              cidr_blocks = ingress.<caret>
            }
          }
        }
      """.trimIndent(), "key", "value"
    )

    completion.doBasicCompletionTest(
      """
        resource "aws_security_group" "x" {
          dynamic "ingress" {
            for_each = local.admin_locations
            iterator = location
            content {
              cidr_blocks = location.<caret>
            }
          }
        }
      """.trimIndent(), "key", "value"
    )
  }

  @Test
  fun testResourceSelectFromForEachValueIteratorCompletion() {
    val locals = """
      locals {
        admin_locations = [
          {
            cidr_range = "xx.xxx.xxx.xxx/xx",
            description = "Office"
          }
        ]
      }
    """.trimIndent()

    completion.doBasicCompletionTest(
      locals + """
        resource "aws_security_group" "x" {
          dynamic "ingress" {
            for_each = local.admin_locations
            content {
              cidr_blocks = ingress.value.<caret>
            }
          }
        }
      """.trimIndent(), "cidr_range", "description"
    )

    completion.doBasicCompletionTest(
      locals + """
        resource "aws_security_group" "x" {
          dynamic "ingress" {
            for_each = local.admin_locations
            iterator = location
            content {
              cidr_blocks = location.value.<caret>
            }
          }
        }
      """.trimIndent(), "cidr_range", "description"
    )
  }
}