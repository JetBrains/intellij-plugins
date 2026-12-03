// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.platform.navbar.testFramework.contextNavBarPathStrings
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Assertions.assertIterableEquals
import org.junit.jupiter.api.Test

@TestApplication
class TfNavBarTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun testNavBarResource() {
    myFixture.configureByText("example.tf", """
      resource "aws_s3_bucket" <caret> "example_bucket" {
      }
    """.trimIndent())

    assertNavBarModel(
      moduleRootName,
      "example.tf",
      "resource aws_s3_bucket example_bucket"
    )
  }

  @Test
  fun testNavBarProperties() {
    myFixture.configureByText("example.tf", """
      provider "aws" {
        region = "us-west-2"
      }

      resource "aws_s3_bucket" "example_bucket" {
        bucket = "terraform-example-bucket"
        acl    = "private"                  
        tags = {
          Name<caret> = "ExampleBucket"
          Environment = "Dev"
        }
      }
    """.trimIndent())

    assertNavBarModel(
      moduleRootName,
      "example.tf",
      "resource aws_s3_bucket example_bucket",
      "tags",
      "Name"
    )
  }

  @Test
  fun testNavBarBlock() {
    myFixture.configureByText("example.tf", """
      resource "aws_s3_bucket" "example_bucket" {<caret>
      }
    """.trimIndent())

    assertNavBarModel(
      moduleRootName,
      "example.tf",
      "resource aws_s3_bucket example_bucket"
    )
  }

  @Test
  fun testNavBarObject() {
    myFixture.configureByText("example.tf", """
      resource "aws_s3_bucket" "example_bucket" {
        tags = {<caret>
        }
      }
    """.trimIndent())

    assertNavBarModel(
      moduleRootName,
      "example.tf",
      "resource aws_s3_bucket example_bucket",
      "tags"
    )
  }

  /**
   * The name of the module root. The nav bar shows it as the first item.
   */
  private val moduleRootName: String
    get() = myFixture.tempDirFixture.getFile("")!!.name

  private fun assertNavBarModel(vararg expectedItems: String) {
    val dataContext = (myFixture.editor as EditorEx).getDataContext()
    val items = runReadActionBlocking { contextNavBarPathStrings(dataContext) }
    assertIterableEquals(expectedItems.toList(), items)
  }
}