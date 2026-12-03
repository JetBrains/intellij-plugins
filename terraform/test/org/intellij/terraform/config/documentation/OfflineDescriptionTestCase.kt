// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.documentation

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.config.model.TypeModelProvider
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

@TestApplication
internal class OfflineDescriptionTestCase {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun testOfflineProviderDescriptionExists() {
    val model = TypeModelProvider.globalModel
    myFixture.configureByText("main.tf", """
      terraform {
        required_providers {
          azapi = {
            source  = "Azure/azapi"
            version = "1.13.1"
          }
        }
      }
      provider "az<caret>api" {}
    """.trimIndent())
    val providerType = runReadActionBlocking { model.getProviderType("azapi", myFixture.elementAtCaret) }
    assertNotNull(providerType?.description)
  }

  @Test
  fun testOfflineResourceDescriptionExists() {
    val model = TypeModelProvider.globalModel
    myFixture.configureByText("main.tf", """
      terraform {
        required_providers {
          auth0 = {
            source  = "auth0/auth0"
            version = "1.3.0"
          }
        }
      }
      
      resource "auth0<caret>_action" "action" {
        code = ""
        name = ""
      }
    """.trimIndent())
    val providerType = runReadActionBlocking { model.getResourceType("auth0_action", myFixture.elementAtCaret) }
    assertNotNull(providerType?.description)
  }

  @Test
  fun testOfflineDatasourceDescriptionExists() {
    val model = TypeModelProvider.globalModel
    myFixture.configureByText("main.tf", """
      terraform {
        required_providers {
          auth0 = {
            source  = "auth0/auth0"
            version = "1.3.0"
          }
        }
      }
      data "auth0_a<caret>ttack_protection" "protection" {
        
      }
    """.trimIndent())
    val providerType = runReadActionBlocking { model.getDataSourceType("auth0_attack_protection", myFixture.elementAtCaret) }
    assertNotNull(providerType?.description)
  }

}