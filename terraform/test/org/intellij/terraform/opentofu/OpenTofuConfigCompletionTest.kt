// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.opentofu

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.tfCompletionFixture
import org.intellij.terraform.stack.TfComponentCompletionTest.Companion.assertNoTfComponentBlocks
import org.intellij.terraform.stack.TfDeployCompletionTest.Companion.assertNoTfDeployBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoStackBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoTerragruntBlocks
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

@TestApplication
internal class OpenTofuConfigCompletionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val completion by tfCompletionFixture(projectFixture)

  @Test
  fun testTofuBlockCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        <caret>
      }
      """)
    completion.fixture.testCompletionVariants(file.virtualFile.name, "backend", "cloud", "encryption", "experiments", "provider_meta",
                                     "required_providers", "required_version")
  }

  @Test
  fun testAllowedRootBlockInTofu() {
    val file = completion.fixture.configureByText("main.tofu", "<caret>")
    val completionVariants = completion.fixture.getCompletionVariants(file.virtualFile.name).orEmpty()
    assertThat(completionVariants).isNotEmpty()
    assertFalse("action" in completionVariants, "Terraform-only action block should not appear in .tofu file")

    val fileExtension = OpenTofuFileType.defaultExtension
    assertNoTerragruntBlocks(fileExtension, completionVariants, listOf("terraform", "locals"))
    assertNoStackBlocks(fileExtension, completionVariants)

    assertNoTfComponentBlocks(fileExtension, completionVariants, listOf("provider", "variable", "output", "removed", "locals"))
    assertNoTfDeployBlocks(fileExtension, completionVariants)
  }

  @Test
  fun testTofuEncryptionBlockPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          <caret>
        }
      }
      """)
    completion.fixture.testCompletionVariants(file.virtualFile.name, "key_provider", "method", "state", "plan", "remote_state_data_sources")
  }


  @Test
  fun testTofuEncryptionProvidersCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "<caret>" "" { }
        }
      }
      """)
    completion.fixture.testCompletionVariants(file.virtualFile.name, "pbkdf2", "aws_kms", "gcp_kms")
  }

  @Test
  fun testTofuPbkdf2EncryptionProviderPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "pbkdf2" "" {
            <caret>
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "passphrase", "key_length", "iterations", "salt_length", "hash_function")
  }

  @Test
  fun testTofuAwsKmsEncryptionProviderPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "aws_kms" "" {
            <caret>
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "kms_key_id", "key_spec", "region")
  }

  @Test
  fun testTofuGcpKmsEncryptionProviderPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "gcp_kms" "" {
            <caret>
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "kms_encryption_key", "key_length")
  }

  @Test
  fun testEncryptionMethodTypesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          method "<caret>" "" { }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "unencrypted", "aes_gcm")
  }

  @Test
  fun testAesGcmEncryptionMethodPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          method "aes_gcm" "aes_enc" {
            <caret>
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "keys")
  }

  @Test
  fun testAesGcmEncryptionMethodPropertyValueCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          method "aes_gcm" "aes_enc" {
            keys = <caret>
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "key_provider")
  }


  @Test
  fun testUnencryptedEncryptionMethodPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          method "unencrypted" "migrate" {
            <caret>
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name)
  }

  @Test
  fun testStatePropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          state {
            <caret>
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "enforced", "fallback", "method")
  }

  @Test
  fun testStateFallbackPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          state {
            enforced = true
            fallback {
              <caret>
            }
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "method")
  }

  @Test
  fun testPlanPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          plan {
            <caret>
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "enforced", "fallback", "method")
  }

  @Test
  fun testPlanFallbackPropertiesCompletion() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          plan {
            enforced = true
            fallback {
              <caret>
            }
          }
        }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "method")
  }

  @Test
  fun testKeyProviderTypesCompletionTest() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "some_key_provider" "some_name" {
            # Key provider options here
          }
          
          key_provider "another_key_provider" "another_name" {
            # Key provider options here
          }
      
          method "some_method" "some_method_name" {
            # Method options here
            keys = key_provider.<caret>
          }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "some_key_provider", "another_key_provider")
  }

  @Test
  fun testKeyProviderNamesCompletionTest() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "some_key_provider" "some_name" {
            # Key provider options here
          }
          
          key_provider "another_key_provider" "another_name" {
            # Key provider options here
          }
      
          method "some_method" "some_method_name" {
            # Method options here
            keys = key_provider.some_key_provider.<caret>
          }
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "some_name")
  }

  @Test
  fun testMethodTypesCompletionTest() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "some_key_provider" "some_name" {
            # Key provider options here
          }
          
          method "some_method" "some_method_name" {
            # Method options here
            keys = key_provider.some_key_provider.some_name
          }

          method "another_method" "another_method_name" {
            # Method options here
            keys = key_provider.some_key_provider.some_name
          }
          
          state {
            # Encryption/decryption for state data
            method = method.<caret>
          }
          
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "some_method", "another_method")
  }

  @Test
  fun testMethodPrefixCompletionTest() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "some_key_provider" "some_name" {
            # Key provider options here
          }
          
          method "some_method" "some_method_name" {
            # Method options here
            keys = key_provider.some_key_provider.some_name
          }

          method "another_method" "another_method_name" {
            # Method options here
            keys = key_provider.some_key_provider.some_name
          }
          
          state {
            # Encryption/decryption for state data
            method = <caret>
          }
          
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "method")
  }


  @Test
  fun testMethodIdsCompletionTest() {
    val file = completion.fixture.configureByText("main.tofu", """ 
      terraform {
        encryption {
          key_provider "some_key_provider" "some_name" {
            # Key provider options here
          }
          
          method "some_method" "some_method_name" {
            # Method options here
            keys = key_provider.some_key_provider.some_name
          }

          method "some_method" "some_method_name2" {
            # Method options here
            keys = key_provider.some_key_provider.some_name
          }

          method "another_method" "another_method_name" {
            # Method options here
            keys = key_provider.some_key_provider.some_name
          }
          
          state {
            # Encryption/decryption for state data
            method = method.some_method.<caret>
          }
          
      }
      """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "some_method_name", "some_method_name2")
  }

  @Test
  fun testEphemeralResourcesAtTopLevel() {
    val file = completion.fixture.configureByText("main.tofu", """
       al<caret>
     """.trimIndent())
    completion.fixture.testCompletionVariants(file.virtualFile.name, "ephemeral", "locals")
  }
}