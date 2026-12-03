// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.terragrunt

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.config.hclCompletionFixture
import org.intellij.terraform.hil.HILLanguage
import org.junit.jupiter.api.Test

@TestApplication
internal class TerragruntHilCompletionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val completion by hclCompletionFixture(projectFixture, TERRAGRUNT_MAIN_FILE, HILLanguage)

  @Test
  fun testHilTerragruntFunctions() {
    completion.doBasicCompletionTest($$"""
      terraform {
        source = "${get_par<caret>("root")}/modules/vpc"
      }
    """.trimIndent(), "get_parent_terragrunt_dir", "get_path_from_repo_root", "get_path_to_repo_root", "get_terraform_commands_that_need_parallelism")

    completion.doBasicCompletionTest($$"""
      terraform {
        extra_arguments "common_var" {
          arguments = [
            "-var-file=${get_terragrunt_dir()}/${path_relative<caret>}/common.tfvars",
          ]
        }
      }
    """.trimIndent(), "path_relative_from_include", "path_relative_to_include")

    completion.doBasicCompletionTest($$"""
      include "env" {
        path   = "${get_terragrunt_dir()}/../../_env/app.hcl"
      }
      # Construct the terraform.source attribute using the source_base_url and custom version v0.2.0
      terraform {
        source = "${incl<caret>}?ref=v0.2.0"
      },
    """.trimIndent(), "include"
    )
  }
}