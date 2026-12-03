// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.opentofu

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.hcl.psi.HCLBlock
import org.intellij.terraform.hcl.psi.getNameElementUnquoted
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
internal class OpenTofuReferencesTest  {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun testEncryptionMethodProviderReference() {
     myFixture.configureByText("main.tofu", """
       terraform {
         encryption {
           key_provider "some_key_provider" "some_name" {
           }

           method "some_method" "some_method_name" {
             keys = key_provider.some_key_provider.s<caret>ome_name
           }

           state {
             method = method.some_method.some_method_name
           }

           plan {
             method = method.some_method.some_method_name
           }
         }
       }
     """.trimIndent())
    val psiElement = runReadActionBlocking { myFixture.elementAtCaret }
    assertTrue(psiElement is HCLBlock)
    assertNotNull( (psiElement as HCLBlock).`object`)
    runReadActionBlocking {
      assertEquals(psiElement.getNameElementUnquoted(1), "some_key_provider")
      assertEquals(psiElement.getNameElementUnquoted(2), "some_name")
    }
  }

  @Test
  fun testEncryptionStateMethodReference() {
    myFixture.configureByText("main.tofu", """
       terraform {
         encryption {
           key_provider "some_key_provider" "some_name" {
           }

           method "some_method" "some_method_name" {
             keys = key_provider.some_key_provider.some_name
           }

           state {
             method = method.some_method.some_me<caret>thod_name
           }

           plan {
             method = method.some_method.some_method_name
           }
         }
       }
     """.trimIndent())
    val psiElement = runReadActionBlocking { myFixture.elementAtCaret }
    assertTrue(psiElement is HCLBlock)
    assertNotNull( (psiElement as HCLBlock).`object`)
    runReadActionBlocking {
      assertEquals(psiElement.getNameElementUnquoted(1), "some_method")
      assertEquals(psiElement.getNameElementUnquoted(2), "some_method_name")
    }
  }

  @Test
  fun testEncryptionStateFallbackMethodReference() {
    myFixture.configureByText("main.tofu", """
       terraform {
         encryption {
           key_provider "some_key_provider" "some_name" {
           }

           method "unencrypted" "migrate" {}

           method "some_method" "some_method_name" {
             keys = key_provider.some_key_provider.some_name
           }

           state {
             method = method.some_method.some_method_name
             fallback {
               method = method.unencrypted.mig<caret>rate
             }
           }

           plan {
             method = method.some_method.some_method_name
           }
         }
       }
     """.trimIndent())
    val psiElement = runReadActionBlocking { myFixture.elementAtCaret }
    assertTrue(psiElement is HCLBlock)
    assertNotNull( (psiElement as HCLBlock).`object`)
    runReadActionBlocking {
      assertEquals(psiElement.getNameElementUnquoted(1), "unencrypted")
      assertEquals(psiElement.getNameElementUnquoted(2), "migrate")
    }
  }


  @Test
  fun testEncryptionPlanMethodReference() {
    myFixture.configureByText("main.tofu", """
       terraform {
         encryption {
           key_provider "some_key_provider" "some_name" {
           }

           method "some_method" "some_method_name" {
             keys = key_provider.some_key_provider.some_name
           }

           state {
             method = method.some_method.some_method_name
           }

           plan {
             method = method.some_method.some_me<caret>thod_name
           }
         }
       }
     """.trimIndent())
    val psiElement = runReadActionBlocking { myFixture.elementAtCaret }
    assertTrue(psiElement is HCLBlock)
    assertNotNull( (psiElement as HCLBlock).`object`)
    runReadActionBlocking {
      assertEquals(psiElement.getNameElementUnquoted(1), "some_method")
      assertEquals(psiElement.getNameElementUnquoted(2), "some_method_name")
    }
  }

  @Test
  fun testEncryptionPlanFallbackMethodReference() {
    myFixture.configureByText("main.tofu", """
       terraform {
         encryption {
           key_provider "some_key_provider" "some_name" {
           }

           method "unencrypted2" "migrate2" {}

           method "some_method" "some_method_name" {
             keys = key_provider.some_key_provider.some_name
           }

           state {
             method = method.some_method.some_method_name
           }

           plan {
             method = method.some_method.some_method_name
             fallback {
               method = method.unencrypted2.mig<caret>rate2
             }
           }
         }
       }
     """.trimIndent())
    val psiElement = runReadActionBlocking { myFixture.elementAtCaret }
    assertTrue(psiElement is HCLBlock)
    assertNotNull( (psiElement as HCLBlock).`object`)
    runReadActionBlocking {
      assertEquals(psiElement.getNameElementUnquoted(1), "unencrypted2")
      assertEquals(psiElement.getNameElementUnquoted(2), "migrate2")
    }
  }


}