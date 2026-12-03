// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.documentation

import com.intellij.codeInsight.navigation.actions.GotoDeclarationAction
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.util.text.StringUtil
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.psi.util.childrenOfType
import com.intellij.psi.util.startOffset
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.psi.TfDocumentPsi
import org.intellij.terraform.hcl.psi.HCLBlock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@TestApplication
internal class DocReferenceTestCase {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun testCorrectDocReferencesPresent() {
    val terraformConfigFile = myFixture.configureByText("main.tf", """
        terraform {
          required_providers {
            docker = {
              source  = "kreuzwerker/docker"
              version = "~> 3.0.2"
            }
          }
          required_version = "~> 1.2"
        }
        provider "docker" {
          host = "npipe:////./pipe/docker_engine"
        }
        data "docker_image" "foo" {
          name = "image1"
        }
        variable "foo" {
          type = string
        }
        resource "docker_container" "foo" {
          triggers = {
            foo = var.foo
          }
          image = "busybox"
          name  = "mycontainer"
        }
        output "foo" {
          value = var.foo
        }
      """.trimIndent())
    val namedConfigBlocks = runReadActionBlocking { terraformConfigFile.childrenOfType<HCLBlock>().filter { it.nameElements.size > 1 } }
    assertEquals(5, namedConfigBlocks.size)
    val (documented, unDocumented) = timeoutRunBlocking {
      withContext(Dispatchers.EDT) {
        namedConfigBlocks.map { it.nameElements[1] }.partition {
          val offset = it.startOffset + 1
          myFixture.editor.caretModel.moveToOffset(offset)
          myFixture.elementAtCaret is TfDocumentPsi
        }
      }
    }
    assertEquals(2, documented.size)
    assertEquals(3, unDocumented.size)
    assertThat(runReadActionBlocking { documented.map { StringUtil.unquoteString(it.text) } }).containsExactlyInAnyOrderElementsOf(listOf("docker_image", "docker_container"))
    assertThat(runReadActionBlocking { unDocumented.map { StringUtil.unquoteString(it.text) } }).containsExactlyInAnyOrderElementsOf(listOf("docker", "foo", "foo"))
  }

  @Test
  fun testDocReferenceDoesntBreakVarDeclaration() {
    myFixture.configureByText("main.tf", """
        variable "fo<caret>o" {
          type = string
        }        
        resource "docker_container" "foo" {
          image = "nginx:latest"
          name  = var.foo
        }
        import {
          id = "875c4869a54412110fe2d5daa0673b423e5cbeb58482869c90689333c5be6578"
          to = docker_container.foo
        }
        output "foo" {
          value       = docker_container.foo.container_logs
          description = var.foo
        }
      """.trimIndent())
    timeoutRunBlocking {
      readAction {
        val elementAtCaret = myFixture.elementAtCaret
        val findUsages = myFixture.findUsages(elementAtCaret)
        assertEquals(2, findUsages.size)
        findUsages.forEach { usage ->
          assertEquals(usage.element?.text, "foo")
        }
        val targetElements = GotoDeclarationAction.findAllTargetElements(myFixture.project, myFixture.editor, myFixture.caretOffset)
        assertEquals(0, targetElements.size)
      }
    }
  }

  @Test
  fun testDocReferenceDoesntBreakVarReference() {
    myFixture.configureByText("main.tf", """
        variable "foo" {
          type = string
        }        
        resource "docker_container" "foo" {
          image = "nginx:latest"
          name  = var.foo
        }
        import {
          id = "875c4869a54412110fe2d5daa0673b423e5cbeb58482869c90689333c5be6578"
          to = docker_container.foo
        }
        output "foo" {
          value       = docker_container.foo.container_logs
          description = var.fo<caret>o
        }
      """.trimIndent())
    timeoutRunBlocking {
      readAction {
        val elementAtCaret = myFixture.elementAtCaret
        val findUsages = myFixture.findUsages(elementAtCaret)
        assertEquals(2, findUsages.size)
        findUsages.forEach { usage ->
          assertEquals(usage.element?.text, "foo")
        }
        val targetElements = GotoDeclarationAction.findAllTargetElements(myFixture.project, myFixture.editor, myFixture.caretOffset)
        assertEquals(1, targetElements.size)
        assertEquals(targetElements[0].text, """
            variable "foo" {
              type = string
            }
        """.trimIndent())
      }
    }
  }

  @Test
  fun testDocReferenceDoesntBreakBlockDeclaration() {
    myFixture.configureByText("main.tf", """
        variable "foo" {
          type = string
        }        
        resource "docker_container" "f<caret>oo" {
          image = "nginx:latest"
          name  = var.foo
        }
        import {
          id = "875c4869a54412110fe2d5daa0673b423e5cbeb58482869c90689333c5be6578"
          to = docker_container.foo
        }
        output "foo" {
          value       = docker_container.foo.container_logs
          description = var.foo
        }
      """.trimIndent())
    timeoutRunBlocking {
      readAction {
        val elementAtCaret = myFixture.elementAtCaret
        val findUsages = myFixture.findUsages(elementAtCaret)
        assertEquals(2, findUsages.size)
        findUsages.forEach { usage ->
          assertEquals(usage.element?.text, "foo")
        }
        val targetElements = GotoDeclarationAction.findAllTargetElements(myFixture.project, myFixture.editor, myFixture.caretOffset)
        assertEquals(0, targetElements.size)
      }
    }
  }

  @Test
  fun testDocReferenceDoesntBreakBlockReference() {
    myFixture.configureByText("main.tf", """
        variable "foo" {
          type = string
        }        
        resource "docker_container" "foo" {
          image = "nginx:latest"
          name  = var.foo
        }
        import {
          id = "875c4869a54412110fe2d5daa0673b423e5cbeb58482869c90689333c5be6578"
          to = docker_container.fo<caret>o
        }
        output "foo" {
          value       = docker_container.foo.container_logs
          description = var.foo
        }
      """.trimIndent())
    timeoutRunBlocking {
      readAction {
        val elementAtCaret = myFixture.elementAtCaret
        val findUsages = myFixture.findUsages(elementAtCaret)
        assertEquals(2, findUsages.size)
        findUsages.forEach { usage ->
          assertEquals(usage.element?.text, "foo")
        }
        val targetElements = GotoDeclarationAction.findAllTargetElements(myFixture.project, myFixture.editor, myFixture.caretOffset)
        assertEquals(1, targetElements.size)
        assertEquals(targetElements[0].text, """
            resource "docker_container" "foo" {
              image = "nginx:latest"
              name  = var.foo
            }
        """.trimIndent())
      }
    }
  }


}