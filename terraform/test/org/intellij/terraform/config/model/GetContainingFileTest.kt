// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.model

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.psi.PsiManager
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.FileContentUtilCore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

@TestApplication
class GetContainingFileTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)



  @Test
  fun testDetectPhysicalFile() {
    myFixture.configureByText("main.tf", """
      resource "exa<caret>mple" "example" {
        for_each = {
        for index, vm in local.virtual_machines :
        vm.name => vm
        }
        name       = each.value.name
        ip_address = each.value.ip_address
      }
    """.trimIndent())
    val containingFile = runReadActionBlocking { getContainingFile(myFixture.elementAtCaret) ?: throw AssertionError("Containing file for the existing valid file should not be null") }
    assertEquals("main.tf", containingFile.name, "Containing file should be detected properly")
  }

  @Test
  fun testDetectLightVirtualFile() {
    val virtualFile = LightVirtualFile("main.tf", """
      resource "example" "example" {
        for_each = {
        for index, vm in local.virtual_machines :
        vm.name => vm
        }
        name       = each.value.name
        ip_address = each.value.ip_address
      }
    """.trimIndent())
    val psiFile = runReadActionBlocking { PsiManager.getInstance(myFixture.project).findFile(virtualFile) ?: throw AssertionError("We should be able to create PSI for a light virtual file") }
    val containingFile = runReadActionBlocking { getContainingFile(psiFile.firstChild.firstChild) ?: throw AssertionError("Containing file for the existing valid light virtual file should not be null") }
    assertEquals("main.tf", containingFile.name, "We should be able to detect containing file for an Light Virtual File")
  }

  @Test
  fun testDetectWithInvalidFile() {
    val psiFile = myFixture.configureByText("main.tf", """
      resource "example" "example" {
        for_each = {
        for index, vm in local.virtual_machines :
        vm.name => vm
        }
        name       = each.value.name
        ip_<caret>address = each.value.ip_address
      }
    """.trimIndent())
    val psiElement = runReadActionBlocking { myFixture.elementAtCaret }
    //Let's invalidate the PSI file
    FileContentUtilCore.reparseFiles(psiFile.virtualFile)
    val containingFile = runReadActionBlocking { getContainingFile(psiElement) }
    assertNull(containingFile, "Should not detect containing file for an invalid PSI element")
  }


}