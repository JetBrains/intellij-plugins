// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.model

import com.intellij.openapi.components.service
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.TfTestUtils
import org.intellij.terraform.config.inspection.HclBlockMissingPropertyInspection
import org.intellij.terraform.config.inspection.TfMissingModuleInspection
import org.intellij.terraform.install.TfToolType
import org.intellij.terraform.runtime.TfProjectSettings
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class MissingModuleInspectionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TfTestUtils.getTestDataPath()
    myFixture.project.service<TfProjectSettings>().toolPath = TfToolType.TERRAFORM.getBinaryName()
  }

  @Test
  fun setOfModules() {
    myFixture.enableInspections(TfMissingModuleInspection::class.java)
    // Renamed to `dot_terraform` to satisfy the `no excludes under source roots` smoke test requirement
    myFixture.copyDirectoryToProject("terraform/inspections/missing_module/dot-terraform", ".terraform")
    myFixture.configureByText("main.tf", """
      module "registry_short" {
        source = "terraform-aws-modules/vpc/aws"
      }

      module "registry_short_module" {
        source = "terraform-aws-modules/vpc/aws///modules/vpc-endpoints"
      }

      module "registry_full" {
        source = "registry.terraform.io/terraform-aws-modules/vpc/aws"
      }

      module "registry_full_module" {
        source = "registry.terraform.io/terraform-aws-modules/vpc/aws///modules/vpc-endpoints"
      }

      module "github_https" {
        source = "github.com/terraform-aws-modules/terraform-aws-vpc"
      }

      module "github_https_ref_branch" {
        source = "github.com/terraform-aws-modules/terraform-aws-vpc?ref=master"
      }

      module "github_https_ref_tag" {
        source = "github.com/terraform-aws-modules/terraform-aws-vpc?ref=v3.14.2"
      }

      module "github_https_ref_hash" {
        source = "github.com/terraform-aws-modules/terraform-aws-vpc?ref=c3fd1566df23cc4a2d3447b1964956964b9830a3"
      }

      module "github_https_ref_branch_module" {
        source = "github.com/terraform-aws-modules/terraform-aws-vpc///modules/vpc-endpoints?ref=master"
      }

      module "github_https_ref_tag_module" {
        source = "github.com/terraform-aws-modules/terraform-aws-vpc///modules/vpc-endpoints?ref=v3.14.2"
      }

      module "github_https_ref_hash_module" {
        source = "github.com/terraform-aws-modules/terraform-aws-vpc///modules/vpc-endpoints?ref=c3fd1566df23cc4a2d3447b1964956964b9830a3"
      }

      module "github_git" {
        source = "git@github.com:terraform-aws-modules/terraform-aws-vpc.git"
      }

      module "github_git_module" {
        source = "git@github.com:terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints"
      }

      module "github_git_ref_branch" {
        source = "git@github.com:terraform-aws-modules/terraform-aws-vpc.git?ref=master"
      }

      module "github_git_ref_tag" {
        source = "git@github.com:terraform-aws-modules/terraform-aws-vpc.git?ref=v3.14.2"
      }

      module "github_git_ref_hash" {
        source = "git@github.com:terraform-aws-modules/terraform-aws-vpc.git?ref=c3fd1566df23cc4a2d3447b1964956964b9830a3"
      }

      module "github_git_ref_branch_module" {
        source = "git@github.com:terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints?ref=master"
      }

      module "github_git_ref_tag_module" {
        source = "git@github.com:terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints?ref=v3.14.2"
      }

      module "github_git_ref_hash_module" {
        source = "git@github.com:terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints?ref=c3fd1566df23cc4a2d3447b1964956964b9830a3"
      }

      module "bitbucket" {
        source = "bitbucket.org/hashicorp/tf-test-git"
      }

      module "bitbucket_ref_branch" {
        source = "bitbucket.org/hashicorp/tf-test-git?ref=master"
      }

      module "bitbucket_ref_hash" {
        source = "bitbucket.org/hashicorp/tf-test-git?ref=9077dc1fa372aaeda1b2580eabf5627669be1e9b"
      }

      module "generic_git_https" {
        source = "git::https://github.com/terraform-aws-modules/terraform-aws-vpc.git"
      }

      module "generic_git_https_ref_branch" {
        source = "git::https://github.com/terraform-aws-modules/terraform-aws-vpc.git?ref=master"
      }

      module "generic_git_https_ref_tag" {
        source = "git::https://github.com/terraform-aws-modules/terraform-aws-vpc.git?ref=v3.14.2"
      }

      module "generic_git_https_ref_hash" {
        source = "git::https://github.com/terraform-aws-modules/terraform-aws-vpc.git?ref=c3fd1566df23cc4a2d3447b1964956964b9830a3"
      }

      module "generic_git_https_ref_branch_module" {
        source = "git::https://github.com/terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints?ref=master"
      }

      module "generic_git_https_ref_tag_module" {
        source = "git::https://github.com/terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints?ref=v3.14.2"
      }

      module "generic_git_https_ref_hash_module" {
        source = "git::https://github.com/terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints?ref=c3fd1566df23cc4a2d3447b1964956964b9830a3"
      }

      module "generic_git_ssh" {
        source = "git::ssh://git@github.com/terraform-aws-modules/terraform-aws-vpc.git"
      }

      module "generic_git_ssh_ref" {
        source = "git::ssh://git@github.com/terraform-aws-modules/terraform-aws-vpc.git?ref=v3.14.2"
      }

      module "generic_git_ssh_module" {
        source = "git::ssh://git@github.com/terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints"
      }

      module "generic_git_ssh_ref_module" {
        source = "git::ssh://git@github.com/terraform-aws-modules/terraform-aws-vpc.git///modules/vpc-endpoints?ref=v3.14.2"
      }

      <warning descr="Cannot locate module locally: Could not find module directory in `${myFixture.tempDirFixture.getFile("")!!.name}/.terraform/modules`">module "unresolved" {
        source = "git::ssh://git@github.com/not-found"
      }</warning>

    """.trimIndent())
    
    myFixture.checkHighlighting()

  }

  @Test
  fun testDynamicSourceFromVariableAndLocalInTf() {
    myFixture.enableInspections(TfMissingModuleInspection::class.java)
    myFixture.addFileToProject("common_modules/pattern/eks/main.tf", "")
    myFixture.configureByText("main.tf", $$"""
      variable "root" { 
        type        = string
        description = "The path to the Terraform lib directory"
        default     = "./common_modules"   
      }
      
      locals { sub = "pattern" }

      module "eks" {
        source = "${var.root}/${local.sub}/eks"
      }
    """.trimIndent())

    myFixture.checkHighlighting()
  }

  @Test
  fun testDynamicSourceFromVariableInTofu() {
    myFixture.enableInspections(TfMissingModuleInspection::class.java)
    myFixture.addFileToProject("common_modules/main.tofu", "")
    myFixture.configureByText("main.tofu", """
      variable "root" { default = "./common_modules" }

      module "common" {
        source = var.root
      }
    """.trimIndent())

    myFixture.checkHighlighting()
  }

  @Test
  fun testUnresolvableDynamicSourceInTf() {
    myFixture.enableInspections(TfMissingModuleInspection::class.java)
    myFixture.configureByText("main.tf", $$"""
      variable "some_var" { }
      
      <warning descr="Cannot locate module locally: Cannot get module source value">module "eks" {
        source = "${var.test_var}/eks"
      }</warning>
    """.trimIndent())

    myFixture.checkHighlighting()
  }

  @Test
  fun testMissingPropertyWithDynamicSourceInTofu() {
    myFixture.enableInspections(TfMissingModuleInspection::class.java)
    myFixture.enableInspections(HclBlockMissingPropertyInspection::class.java)

    myFixture.addFileToProject("common_modules/sub_dir/main.tofu", """variable "test_var" {}""")
    myFixture.configureByText("main.tofu", """
      locals { default_path = "./common_modules/sub_dir"}
      
      module <warning descr="Missing required properties: test_var">"eks"</warning> {
        source = local.default_path
      }
    """.trimIndent())

    myFixture.checkHighlighting()
  }

  @Test
  fun testPreventStackOverflowInTofu() {
    myFixture.configureByText("main.tofu", """
      locals {
        module_source = local.module_source
      }

      <warning descr="Cannot locate module locally: Cannot get module source value">module "test" {
        source = local.module_source
        variable = "test"
      }</warning>
    """.trimIndent())
    myFixture.enableInspections(TfMissingModuleInspection::class.java)
    myFixture.checkHighlighting()
  }
}