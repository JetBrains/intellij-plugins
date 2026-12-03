// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.codeinsight

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.HclCompletionFixture.Matcher
import org.intellij.terraform.config.TerraformFileType
import org.intellij.terraform.config.model.ActionType
import org.intellij.terraform.config.model.DataSourceType
import org.intellij.terraform.config.model.EphemeralType
import org.intellij.terraform.config.model.ProviderDefinedType
import org.intellij.terraform.config.model.ProviderTier
import org.intellij.terraform.config.model.ResourceType
import org.intellij.terraform.config.model.TfTypeModel
import org.intellij.terraform.config.model.TypeModelProvider.Companion.globalModel
import org.intellij.terraform.config.tfCompletionFixture
import org.intellij.terraform.stack.TfComponentCompletionTest.Companion.assertNoTfComponentBlocks
import org.intellij.terraform.stack.TfDeployCompletionTest.Companion.assertNoTfDeployBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoStackBlocks
import org.intellij.terraform.terragrunt.TerragruntCompletionTest.Companion.assertNoTerragruntBlocks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
@RegistryKey(key = "ide.completion.variant.limit", value = "$COMPLETION_VARIANTS_LIMIT")
internal class TfConfigCompletionTest {
  private val completion by tfCompletionFixture(projectFixture)

  private val commonResourceProperties: List<String> = TfTypeModel.AbstractResource.properties.values
    .filter { it.configurable }
    .map { it.name }

  private val commonDataSourceProperties: List<String> = TfTypeModel.AbstractDataSource.properties.values
    .filter { it.configurable }
    .map { it.name }

  @Test
  fun testBlockKeywordCompletion() {
    completion.doBasicCompletionTest("<caret> {}", TfRootBlockKeywords)
    completion.doBasicCompletionTest("a=1\n<caret> {}", TfRootBlockKeywords)

    completion.doBasicCompletionTest("<caret> ", TfRootBlockKeywords)
    completion.doBasicCompletionTest("a=1\n<caret> ", TfRootBlockKeywords)

    completion.doBasicCompletionTest("\"<caret>\" {}", TfRootBlockKeywords)
    completion.doBasicCompletionTest("\"<caret> {}", TfRootBlockKeywords)
    completion.doBasicCompletionTest("a=1\n\"<caret>\" {}", TfRootBlockKeywords)
    completion.doBasicCompletionTest("a=1\n\"<caret> {}", TfRootBlockKeywords)

    completion.doBasicCompletionTest("\"<caret>\" ", TfRootBlockKeywords)
    completion.doBasicCompletionTest("\"<caret> ", TfRootBlockKeywords)
    completion.doBasicCompletionTest("a=1\n\"<caret>\" ", TfRootBlockKeywords)
    completion.doBasicCompletionTest("a=1\n\"<caret> ", TfRootBlockKeywords)
  }

  @Test
  fun testNoBlockKeywordCompletion() {
    completion.doBasicCompletionTest("a={\n<caret>\n}", 0)
  }

  @Test
  fun testAllowedRootBlockInTerraform() {
    val file = completion.fixture.configureByText("test.tf", "<caret>")
    val completionVariants = completion.fixture.getCompletionVariants(file.virtualFile.name).orEmpty()
    assertThat(completionVariants).isNotEmpty()

    val fileExtension = TerraformFileType.defaultExtension
    assertNoTerragruntBlocks(fileExtension, completionVariants, listOf("terraform", "locals"))
    assertNoStackBlocks(fileExtension, completionVariants)

    assertNoTfComponentBlocks(fileExtension, completionVariants, listOf("provider", "variable", "output", "removed", "locals"))
    assertNoTfDeployBlocks(fileExtension, completionVariants)
  }

  @Test
  fun testResourceTypeCompletion() {
    val matcher = completion.getPartialMatcher(collectTypeNames<ResourceType>())

    completion.doBasicCompletionTest("resource <caret>", matcher)
    completion.doBasicCompletionTest("resource <caret> {}", matcher)
    completion.doBasicCompletionTest("resource <caret> \"aaa\" {}", matcher)
    completion.doBasicCompletionTest("\"resource\" <caret>", matcher)
    completion.doBasicCompletionTest("\"resource\" <caret> {}", matcher)
    completion.doBasicCompletionTest("\"resource\" <caret> \"aaa\" {}", matcher)
  }

  private inline fun <reified T : ProviderDefinedType> collectTypeNames(): List<String> {
    val items = when (T::class) {
                  ResourceType::class -> globalModel.allResources()
                  EphemeralType::class -> globalModel.allEphemeralResources()
                  DataSourceType::class -> globalModel.allDataSources()
                  ActionType::class -> globalModel.allActions()
                  else -> null
                } ?: return emptyList()

    return items.filter { it.provider.tier in ProviderTier.PreferedProviders }
      .map { it.type }
      .sorted()
      .take(ENTRIES_LIST_SIZE)
      .toList()
  }

  @Test
  fun testResourceQuotedTypeCompletion() {
    val matcher = completion.getPartialMatcher(collectTypeNames<ResourceType>())

    completion.doBasicCompletionTest("resource \"<caret>", matcher)
    completion.doBasicCompletionTest("resource '<caret>", matcher)
    completion.doBasicCompletionTest("resource \"<caret>\n{}", matcher)
    completion.doBasicCompletionTest("resource '<caret>\n{}", matcher)
    completion.doBasicCompletionTest("resource \"<caret>\" {}", matcher)
    completion.doBasicCompletionTest("resource \"<caret>\" \"aaa\" {}", matcher)
  }

  @Test
  fun testResourceQuotedKeywordCompletion() {
    val matcher = completion.getPartialMatcher(collectTypeNames<ResourceType>())

    completion.doBasicCompletionTest("\"resource\" \"<caret>", matcher)
    completion.doBasicCompletionTest("\"resource\" '<caret>", matcher)
    completion.doBasicCompletionTest("\"resource\" \"<caret>\n{}", matcher)
    completion.doBasicCompletionTest("\"resource\" '<caret>\n{}", matcher)
    completion.doBasicCompletionTest("\"resource\" \"<caret>\" {}", matcher)
    completion.doBasicCompletionTest("\"resource\" \"<caret>\" \"aaa\" {}", matcher)
  }

  @Test
  fun testResourceCommonPropertyCompletion() {
    completion.doBasicCompletionTest("resource abc {\n<caret>\n}", commonResourceProperties)

    val propertiesWithoutId = commonResourceProperties.toMutableList().apply { remove("id") }
    completion.doBasicCompletionTest("resource \"x\" {\nid='a'\n<caret>\n}", propertiesWithoutId)
    completion.doBasicCompletionTest("resource abc {\n<caret> = true\n}", emptyList())
    completion.doBasicCompletionTest("resource abc {\n<caret> {}\n}", listOf("lifecycle", "connection", "provisioner", "dynamic"))

    completion.doBasicCompletionTest("resource abc {\n<caret>lifecycle {}\n}", listOf("connection", "dynamic", "lifecycle", "provisioner"))
  }

  @Test
  fun testResourceDynamicCompletion() {
    completion.doBasicCompletionTest("resource abc {\n dynamic x {<caret>}\n}", "for_each", "labels", "iterator", "content")
    completion.doBasicCompletionTest("resource abc {\n dynamic <caret> \n}", Matcher.not("lifecycle", "provisioner", "dynamic"))
    completion.doBasicCompletionTest("resource abc {\n dynamic <caret> {}\n}", Matcher.not("lifecycle", "provisioner", "dynamic"))
  }

  @Test
  fun testResourceForEachCompletion() {
    completion.doBasicCompletionTest("resource 'null_resource' 'x' { id = <caret>}", Matcher.not("each"))
    completion.doBasicCompletionTest("resource 'null_resource' 'x' { for_each={}\n id = <caret>}", "each")
    completion.doBasicCompletionTest("resource 'null_resource' 'x' { for_each={}\n id = each.<caret>}", 2, "key", "value")
  }

  @Test
  fun testResourceEachValueCompletion() {
    completion.doBasicCompletionTest(
      """
        resource "aws_instance" "resource-name-test0" {
          for_each = {"vm1" = { type = "t2.micro", ami = "ami-052efd3df9dad4825", name = "resource-terraform-test0" }}
          ami           = each.value.ami
          instance_type = each.value.<caret>
          tags = {
            Name = each.value.name
          }
        }
        """.trimIndent(), 3, "ami", "name", "type")

    completion.doBasicCompletionTest(
      """
        variable "servers" {
          type = map(object({
            instance_type = string
            ami           = string
          }))
          default = {
            web = {
              instance_type = "t2.micro"
              ami           = "ami-12345678"
            }
            app = {
              instance_type = "t2.medium"
              ami           = "ami-87654321"
            }
          }
        }

        resource "aws_instance" "example" {
          for_each = var.servers

          ami           = each.value.<caret>
          instance_type = each.value.instance_type
        }
        """.trimIndent(), 2, "ami", "instance_type")
  }

  @Test
  fun testResourceCommonPropertyCompletionFromModel() {
    val properties = commonResourceProperties.toHashSet()

    val azureResource = globalModel.getResourceType("azurerm_linux_virtual_machine", null)
    assertNotNull(azureResource)
    azureResource?.properties?.values?.filter { it.configurable }?.forEach { properties.add(it.name) }

    completion.doBasicCompletionTest("resource azurerm_linux_virtual_machine x {\n<caret>\n}", properties)
    completion.doBasicCompletionTest("resource azurerm_linux_virtual_machine x {\n<caret> = \"name\"\n}", "size", "location")
    completion.doBasicCompletionTest("resource azurerm_linux_virtual_machine x {\n<caret> = true\n}", "allow_extension_operations",
                          "bypass_platform_safety_checks_on_user_schedule_enabled")
    completion.doBasicCompletionTest("resource azurerm_linux_virtual_machine x {\n<caret> {}\n}", "additional_capabilities")

    //doBasicCompletionTest("resource azurerm_linux_virtual_machine x {\n\"<caret>\"\n}", properties)
    completion.doBasicCompletionTest("resource azurerm_linux_virtual_machine x {\n\"<caret>\" = \"name\"\n}", "size", "location")
    completion.doBasicCompletionTest("resource azurerm_linux_virtual_machine x {\n\"<caret>\" = true\n}", "allow_extension_operations",
                          "bypass_platform_safety_checks_on_user_schedule_enabled")
    completion.doBasicCompletionTest("resource azurerm_linux_virtual_machine x {\n\"<caret>\" {}\n}", "additional_capabilities")

    // Should understand a interpolation result
    completion.doBasicCompletionTest($$"resource azurerm_linux_virtual_machine x {\n<caret> = \"${true}\"\n}") { items ->
      items.containsAll(listOf("allow_extension_operations", "bypass_platform_safety_checks_on_user_schedule_enabled")) &&
      listOf("additional_capabilities", "size", "location").none { it in items }
    }
    // Or not
    completion.doBasicCompletionTest($$"resource azurerm_linux_virtual_machine x {\n<caret> = \"${}\"\n}") { items ->
      items.containsAll(listOf("allow_extension_operations", "bypass_platform_safety_checks_on_user_schedule_enabled", "size", "location")) &&
      "additional_capabilities" !in items
    }
  }

  @Test
  fun testResourceCommonPropertyAlreadyDefinedNotShownAgain() {
    val type = globalModel.getResourceType("azurerm_linux_virtual_machine", null)
    assertNotNull(type)

    // Should not add existing props to completion variants
    completion.doBasicCompletionTest(
      """
        resource azurerm_linux_virtual_machine x {
          <caret>  admin_username = ""
          location = ""
        }
        """.trimIndent(), Matcher.not("admin_username", "location"))
    completion.doBasicCompletionTest(
      """
        resource azurerm_linux_virtual_machine x {
          admin_username = ""
          <caret>  location = ""
        }
        """.trimIndent(), Matcher.not("admin_username", "location"))
    completion.doBasicCompletionTest(
      """
        resource azurerm_linux_virtual_machine x {
          admin_username = ""
          location = ""
          <caret>
        }
        """.trimIndent(), Matcher.not("admin_username", "location"))

    // yet should advice if we stand on it
    completion.doBasicCompletionTest(
      """
        resource azurerm_linux_virtual_machine x {
          admin_username = ""
          <caret>location = ""
        }""".trimIndent(), Matcher.not("admin_username", "location"))
    completion.doBasicCompletionTest("""
      resource azurerm_linux_virtual_machine x {
        <caret>admin_username = ""
        location = ""
      }""".trimIndent(), Matcher.not("location", "admin_username"))
  }

  @Test
  fun testResourceProviderCompletionFromModel() {
    completion.doBasicCompletionTest("provider Z {}\nresource a b {provider=<caret>}", "Z")
    completion.doBasicCompletionTest("provider Z {}\nresource a b {provider='<caret>'}", "Z")
    completion.doBasicCompletionTest("provider Z {}\nresource a b {provider=\"<caret>\"}", "Z")
    completion.doBasicCompletionTest("provider Z {alias='Y'}\nresource a b {provider=<caret>}", "Z.Y")
    completion.doBasicCompletionTest("provider Z {alias='Y'}\nresource a b {provider='<caret>'}", "Z.Y")
    completion.doBasicCompletionTest("provider Z {alias='Y'}\nresource a b {provider=\"<caret>\"}", "Z.Y")
  }

  @Test
  fun testProviderCompletionWithAliases() {
    completion.doBasicCompletionTest("""
      terraform {
        required_providers {
          aws = {
            source                = "hashicorp/aws"
            configuration_aliases = [aws.bar]
          }
        }
      }

      provider "aws" {}
      provider "aws" { alias = "foo" }

      resource "aws_billing_view" "example" {
        name     = "test"
        provider = <caret>
      }
    """.trimIndent(), 3, "aws", "aws.foo", "aws.bar")
  }

  @Test
  fun testResourcePropertyCompletionBeforeInnerBlock() {
    completion.doBasicCompletionTest("resource abc {\n<caret>\nsome_block {}\n}", commonResourceProperties)

    val propertiesWithoutId = commonResourceProperties.filter { it != "id" }
    completion.doBasicCompletionTest("resource \"x\" {\nid='a'\n<caret>\nsome_block {}\n}", propertiesWithoutId)
    completion.doBasicCompletionTest("resource abc {\n<caret> = true\nsome_block {}\n}", emptyList())
  }

  @Test
  fun testResourceDependsOnCompletion() {
    completion.doBasicCompletionTest("resource x y {}\nresource a b {depends_on=['<caret>']}", 1, "x.y")
    completion.doBasicCompletionTest("resource x y {}\nresource a b {depends_on=[\"<caret>\"]}", 1, "x.y")
    completion.doBasicCompletionTest("data x y {}\nresource a b {depends_on=['<caret>']}", 1, "data.x.y")
    completion.doBasicCompletionTest("data x y {}\nresource a b {depends_on=[\"<caret>\"]}", 1, "data.x.y")

    completion.doBasicCompletionTest("resource x y {}\nresource a b {depends_on=[<caret>]}", 1, "x.y")
    completion.doBasicCompletionTest("data x y {}\nresource a b {depends_on=[<caret>]}", 1, "data.x.y")

    completion.doBasicCompletionTest("variable v{}\nresource x y {}\nresource a b {depends_on=[<caret>]}", 2, "x.y", "var.v")
    completion.doBasicCompletionTest("variable v{}\ndata x y {}\nresource a b {depends_on=[<caret>]}", 2, "data.x.y", "var.v")
  }


  @Test
  fun testResourceTypeCompletionGivenDefinedProvidersOrForNoPropsProviders() {
    containsResourceTypes("template_file", "vault_kv_secret")

    val matcher = completion.getPartialMatcher(collectTypeNames<ResourceType>())
    completion.doBasicCompletionTest("provider aws {}\nresource <caret>", matcher)
    completion.doBasicCompletionTest("provider aws {}\nresource <caret> {}", matcher)
    completion.doBasicCompletionTest("provider aws {}\nresource <caret> \"aaa\" {}", matcher)
  }

  private fun containsResourceTypes(vararg elements: String): Boolean = globalModel.allResources()
    .filter { it.provider.tier in ProviderTier.PreferedProviders }
    .map { it.type }
    .toList()
    .containsAll(elements.toList())

  @Test
  fun testResourceNonConfigurablePropertyIsNotAdvised() {
    completion.doBasicCompletionTest("resource \"random_string\" \"x\" { <caret> }") {
      "result" !in it
    }
  }

  //</editor-fold>
  //<editor-fold desc="Data Sources completion tests">

  @Test
  fun testDataSourceTypeCompletion() {
    val matcher = completion.getPartialMatcher(collectTypeNames<DataSourceType>())
    completion.doBasicCompletionTest("data <caret>", matcher)
    completion.doBasicCompletionTest("data <caret> {}", matcher)
    completion.doBasicCompletionTest("data <caret> \"aaa\" {}", matcher)
  }

  @Test
  fun testCheckBlockCompletion() {
    completion.doBasicCompletionTest("check {<caret>}", "assert", "data")
    completion.doBasicCompletionTest(
      $$"""
        check "certificate" {
          assert {
            condition     = aws_acm_certificate.cert.status == "ERRORED"
            error_message = "Certificate status is ${aws_acm_certificate.cert.status}"
          }
          data abc {
            <caret>
          }"
        }
        """.trimIndent(), commonDataSourceProperties)
    completion.doTheOnlyVariantCompletionTest(
      """
        check "certificate" {
          dat<caret>
        }
        """.trimIndent(),
      """
        check "certificate" {
          data "" "" {}
        }
        """.trimIndent(), false
    )
  }

  @Test
  fun testRemovedBlockCompletion() {
    completion.doBasicCompletionTest("removed {<caret>}", 2, "from", "lifecycle")
    completion.doBasicCompletionTest(
      """
        removed {
          from = test
          lifecycle {
            <caret>
          }
        }
        """.trimIndent(), 1, "destroy")
  }

  @Test
  fun testDataSourceQuotedTypeCompletion() {
    val matcher = completion.getPartialMatcher(collectTypeNames<DataSourceType>())

    completion.doBasicCompletionTest("data \"<caret>", matcher)
    completion.doBasicCompletionTest("data '<caret>", matcher)
    completion.doBasicCompletionTest("data \"<caret>\n{}", matcher)
    completion.doBasicCompletionTest("data '<caret>\n{}", matcher)
    completion.doBasicCompletionTest("data \"<caret>\" {}", matcher)
    completion.doBasicCompletionTest("data \"<caret>\" \"aaa\" {}", matcher)
  }

  @Test
  fun testDataSourceQuotedKeywordCompletion() {
    val matcher = completion.getPartialMatcher(collectTypeNames<DataSourceType>())

    completion.doBasicCompletionTest("\"data\" \"<caret>", matcher)
    completion.doBasicCompletionTest("\"data\" '<caret>", matcher)
    completion.doBasicCompletionTest("\"data\" \"<caret>\n{}", matcher)
    completion.doBasicCompletionTest("\"data\" '<caret>\n{}", matcher)
    completion.doBasicCompletionTest("\"data\" \"<caret>\" {}", matcher)
    completion.doBasicCompletionTest("\"data\" \"<caret>\" \"aaa\" {}", matcher)
  }

  @Test
  fun testDataSourceCommonPropertyCompletion() {
    completion.doBasicCompletionTest("data abc {\n<caret>\n}", commonDataSourceProperties)
    val propertiesWithoutId = commonDataSourceProperties.toHashSet().apply { remove("id") }
    completion.doBasicCompletionTest("data \"x\" {\nid='a'\n<caret>\n}", propertiesWithoutId)
    completion.doBasicCompletionTest("data abc {\n<caret> = true\n}", emptyList())

    // lifecycle block for DataSource, that's why size=1
    completion.doBasicCompletionTest("data abc {\n<caret> {}\n}", 1, "lifecycle")
  }

  @Test
  fun testDataSourceCommonPropertyCompletionFromModel() {
    val properties = commonDataSourceProperties.toHashSet()
    val azureDataSource = globalModel.getDataSourceType("azurerm_kubernetes_cluster_node_pool", null)
    assertNotNull(azureDataSource)
    azureDataSource?.properties?.values?.filter { it.configurable }?.forEach { properties.add(it.name) }

    completion.doBasicCompletionTest("data azurerm_kubernetes_cluster_node_pool x {\n<caret>\n}", properties)
    completion.doBasicCompletionTest("data azurerm_kubernetes_cluster_node_pool x {\n<caret> = \"name\"\n}",
                          "kubernetes_cluster_name",
                          "resource_group_name",
                          "provider"
    )
    completion.doBasicCompletionTest("data azurerm_storage_account_blob_container_sas x {\n<caret> = true\n}", "https_only")
    completion.doBasicCompletionTest("data azurerm_storage_account_blob_container_sas x {\n<caret> {}\n}", "lifecycle", "permissions", "timeouts")

    // Should understand interpolation result
    completion.doBasicCompletionTest($$"data  azurerm_storage_account_sas x {\n<caret> = \"${true}\"\n}") { items ->
      items.contains("https_only") && listOf("connection_string", "services").none { it in items }
    }
  }

  @Test
  fun testDataSourceProviderCompletionFromModel() {
    completion.doBasicCompletionTest("provider Z {}\ndata a b {provider=<caret>}", "Z")
    completion.doBasicCompletionTest("provider Z {}\ndata a b {provider='<caret>'}", "Z")
    completion.doBasicCompletionTest("provider Z {}\ndata a b {provider=\"<caret>\"}", "Z")
    completion.doBasicCompletionTest("provider Z {alias='Y'}\ndata a b {provider=<caret>}", "Z.Y")
    completion.doBasicCompletionTest("provider Z {alias='Y'}\ndata a b {provider='<caret>'}", "Z.Y")
    completion.doBasicCompletionTest("provider Z {alias='Y'}\ndata a b {provider=\"<caret>\"}", "Z.Y")
  }

  @Test
  fun testDataSourceDependsOnCompletion() {
    completion.doBasicCompletionTest("resource x y {}\ndata a b {depends_on=['<caret>']}", 1, "x.y")
    completion.doBasicCompletionTest("resource x y {}\ndata a b {depends_on=[\"<caret>\"]}", 1, "x.y")
    completion.doBasicCompletionTest("data x y {}\ndata a b {depends_on=['<caret>']}", 1, "data.x.y")
    completion.doBasicCompletionTest("data x y {}\ndata a b {depends_on=[\"<caret>\"]}", 1, "data.x.y")

    completion.doBasicCompletionTest("resource x y {}\ndata a b {depends_on=[<caret>]}", 1, "x.y")
    completion.doBasicCompletionTest("data x y {}\ndata a b {depends_on=[<caret>]}", 1, "data.x.y")

    completion.doBasicCompletionTest("variable v{}\nresource x y {}\ndata a b {depends_on=[<caret>]}", 2, "x.y", "var.v")
    completion.doBasicCompletionTest("variable v{}\ndata x y {}\ndata a b {depends_on=[<caret>]}", 2, "data.x.y", "var.v")
  }

  @Test
  fun testDataSourceTypeCompletionGivenDefinedProviders() {
    val dataSources = collectTypeNames<DataSourceType>()
    dataSources.containsAll(listOf("template_file", "vault_kv_secret"))

    val matcher = completion.getPartialMatcher(dataSources)
    completion.doBasicCompletionTest("provider aws {}\ndata <caret>", matcher)
    completion.doBasicCompletionTest("provider aws {}\ndata <caret> {}", matcher)
    completion.doBasicCompletionTest("provider aws {}\ndata <caret> \"aaa\" {}", matcher)
  }

  @Test
  fun testOutputBasicCompletion() {
    completion.doBasicCompletionTest("output test1 {<caret>}", 8, "value", "ephemeral", "sensitive")
    completion.doBasicCompletionTest("output test2 {\np<caret>}", "precondition", "description", "depends_on", "deprecated", "type")
  }

  @Test
  fun testVariableBasicCompletion() {
    completion.doBasicCompletionTest("variable test1 {\n<caret>}", 9, "type", "const")
    completion.doBasicCompletionTest("variable test2 {\ns<caret>}", "sensitive", "description")
    completion.doBasicCompletionTest("variable test3 {\nn<caret>}", "nullable", "validation")
    completion.doBasicCompletionTest("variable test4 {\nd<caret>}", "default", "deprecated")
    completion.doBasicCompletionTest(
      "variable test5 {\ne<caret>}", "ephemeral", "type", "sensitive", "description", "nullable", "default"
    )
  }

  @Test
  fun testLifecycleBasicCompletion() {
    completion.doBasicCompletionTest(
      """
        resource null_resource test {
          lifecycle {
            <caret>
          }
        }
        """.trimIndent(), 7, "action_trigger", "create_before_destroy", "ignore_changes", "postcondition",
      "precondition", "prevent_destroy", "replace_triggered_by"
    )

    completion.doBasicCompletionTest(
      """
        data "abbey_identity" "test" {
          id = ""
          lifecycle {
            <caret>
          }
        }
        """.trimIndent(), 2, "precondition", "postcondition")

    completion.doBasicCompletionTest(
      """
        resource null_resource test {
          lifecycle {
            create_before_destroy = f<caret>
          }
        }
        """.trimIndent(), "false")
  }

  @Test
  fun testOutputDependsOnCompletion() {
    completion.doBasicCompletionTest("output o {<caret>}", "depends_on")

    completion.doBasicCompletionTest("resource x y {}\noutput o {depends_on=[<caret>]}", 1, "x.y")
    completion.doBasicCompletionTest("resource x y {}\noutput o {depends_on=['<caret>']}", 1, "x.y")
    completion.doBasicCompletionTest("resource x y {}\noutput o {depends_on=[\"<caret>\"]}", 1, "x.y")
    completion.doBasicCompletionTest("data x y {}\noutput o {depends_on=[<caret>]}", 1, "data.x.y")
    completion.doBasicCompletionTest("data x y {}\noutput o {depends_on=['<caret>']}", 1, "data.x.y")
    completion.doBasicCompletionTest("data x y {}\noutput o {depends_on=[\"<caret>\"]}", 1, "data.x.y")

    completion.doBasicCompletionTest("variable v{}\nresource x y {}\noutput o {depends_on=[<caret>]}", 2, "x.y", "var.v")
    completion.doBasicCompletionTest("variable v{}\ndata x y {}\noutput o {depends_on=[<caret>]}", 2, "data.x.y", "var.v")
  }

  @Test
  fun testVariableTypeCompletion() {
    completion.completeInvocationCount = 1 // Ensure there would not be 'null', 'true' and 'false' variants
    completion.doBasicCompletionTest("variable v { type = <caret> }", 9,
                          "any", "string", "number", "bool", "list", "set", "map", "object", "tuple")
    completion.doBasicCompletionTest("variable v { type = object(x=<caret>) }", 10,
                          "any", "string", "number", "bool", "list", "set", "map", "object", "tuple", "optional")
    completion.doBasicCompletionTest("variable v { type = object(x=optional(<caret>)) }", 9,
                          "any", "string", "number", "bool", "list", "set", "map", "object", "tuple")
    completion.doBasicCompletionTest("variable v { type = object(x=list(<caret>)) }", 9,
                          "any", "string", "number", "bool", "list", "set", "map", "object", "tuple")

    completion.doBasicCompletionTest("variable v { type = object(x=<caret>optional()) }", 10,
                          "any", "string", "number", "bool", "list", "set", "map", "object", "tuple", "optional")
  }

  @Test
  fun testSpecialHasDynamicAttributesPropertyNotAdvised() {
    completion.doBasicCompletionTest("data \"terraform_remote_state\" \"x\" { <caret> }") { items ->
      items.contains("backend") && "__has_dynamic_attributes" !in items
    }
  }

  @Test
  fun testModuleProvidersPropertyCompletion() {
    completion.fixture.addFileToProject("module/a.tf", "provider aws {}\nprovider aws {alias=\"second\"}")
    // via TfPropertyObjectKeyCompletionProvider
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            <caret> 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            "<caret>" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            a<caret> 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            "a<caret>" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            <caret>aws = "aws" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            "<caret>aws" = "aws" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            <caret> = "aws" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            "<caret>" = "aws" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            aws = "aws"
            <caret>
          }
        }
        """.trimIndent(), "aws.second")
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            <caret>
            aws = "aws" 
          }
        }
        """.trimIndent(), "aws.second")


    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers = {
            aws = <caret> 
          }
        }
        """.trimIndent(), 0)
  }

  @Test
  fun testModuleProvidersBlockCompletion() {
    completion.fixture.addFileToProject("module/a.tf", "provider aws {}\nprovider aws {alias=\"second\"}")
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            <caret> 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            "<caret>" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            a<caret> 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            "a<caret>" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            <caret>aws = "aws" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            "<caret>aws" = "aws" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            <caret> = "aws" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            "<caret>" = "aws" 
          }
        }
        """.trimIndent(), listOf("aws", "aws.second"))
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            aws = "aws"
            <caret>
          }
        }
        """.trimIndent(), "aws.second")
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            <caret>
            aws = "aws" 
          }
        }
        """.trimIndent(), "aws.second")
    completion.doBasicCompletionTest(
      """
        module x {
          source = "./module/"
          providers {
            aws = <caret> 
          }
        }
        """.trimIndent(), 0)
  }

  @Test
  fun testModuleObjectVariableCompletion() {
    completion.doBasicCompletionTest(
      """
        variable "obj-var" {
          type = object({
            var1 = string
            var2 = list(string)
            var3 = object({
              var4 = object({
                var6 = list(any)
                var7 = list(bool)
                var8 = list(number)
              })
            })
          })
        }

        module "test" {
          source = "./"

          obj-var = {
            var1 = ""
            var2 = []
            var3 = {
              var4 = {
                <caret>
              }
            }
          }
        }
      """.trimIndent(), listOf("var6", "var7", "var8"))

    completion.fixture.addFileToProject("directory/sub_directory/variables.tf", """
      variable "obj-var" {
        type = object({
          var1 = string
          var2 = list(string)
          var3 = object({
            var4 = string
            var5 = list(string)
          })
        })
      }
    """.trimIndent())
    completion.doBasicCompletionTest(
      """
        module "test" {
          source = "./directory/sub_directory"

          obj-var = {
            <caret>
          }
        }
      """.trimIndent(), 3, "var1", "var2", "var3")
  }

  @Test
  fun testModuleProvidersValueCompletion() {
    completion.fixture.addFileToProject("module/a.tf", "provider aws {}\nprovider aws {alias=\"second\"}")
    // via TfPropertyObjectKeyCompletionProvider
    completion.doBasicCompletionTest(
      """
        provider aws {}module x {
          source = "./module/"
          providers = {
            aws=<caret> 
          }
        }
        """.trimIndent(), "aws")
    completion.doBasicCompletionTest(
      """
        provider aws {alias="first"}module x {
          source = "./module/"
          providers {
            aws=<caret> 
          }
        }
        """.trimIndent(), "aws.first")
    completion.doBasicCompletionTest(
      """
        provider aws {alias="first"}module x {
          source = "./module/"
          providers {
            aws="<caret>" 
          }
        }
        """.trimIndent(), "aws.first")
  }

  @Test
  fun testModuleForEachCompletion() {
    completion.doBasicCompletionTest("module 'x' { id = <caret>}", Matcher.not("each"))
    completion.doBasicCompletionTest("module 'x' { for_each={}\n id = <caret>}", "each")
    completion.doBasicCompletionTest("module 'x' { for_each={}\n id = each.<caret>}", 2, "key", "value")
  }

  @Test
  fun testModuleDependsOnCompletion() {
    completion.doBasicCompletionTest("resource x y {}\nmodule b {depends_on=['<caret>']}", 1, "x.y")
    completion.doBasicCompletionTest("resource x y {}\nmodule b {depends_on=[\"<caret>\"]}", 1, "x.y")
    completion.doBasicCompletionTest("data x y {}\nmodule b {depends_on=['<caret>']}", 1, "data.x.y")
    completion.doBasicCompletionTest("data x y {}\nmodule b {depends_on=[\"<caret>\"]}", 1, "data.x.y")

    completion.doBasicCompletionTest("resource x y {}\nmodule b {depends_on=[<caret>]}", 1, "x.y")
    completion.doBasicCompletionTest("data x y {}\nmodule b {depends_on=[<caret>]}", 1, "data.x.y")

    completion.doBasicCompletionTest("variable v{}\nresource x y {}\nmodule b {depends_on=[<caret>]}", 2, "x.y", "var.v")
    completion.doBasicCompletionTest("variable v{}\ndata x y {}\nmodule b {depends_on=[<caret>]}", 2, "data.x.y", "var.v")
  }

  @Test
  fun testImportBlockProperties() {
    completion.doBasicCompletionTest("""
      import {
        <caret>
      }
    """.trimIndent(), "id", "to", "provider", "for_each")
  }

  @Test
  fun testCompleteResourceFromAnotherModuleInImportBlock() {
    completion.fixture.addFileToProject("submodule/sub.tf", """
      resource "MyType" "MyName" {}
      
      """.trimIndent())
    completion.fixture.configureByText("main.tf", """
      import {
        id = "terraform"
        to = module.submodule.<caret>
      }
      
      module "submodule" {
        source = "./submodule"
      }
      
      """.trimIndent())
    completion.fixture.testCompletionVariants("main.tf", "MyType.MyName")
  }

  @Test
  fun testCompleteResourceFromMovedBlock() {
    completion.fixture.addFileToProject("modules/compute/main.tf", """ 
      resource "aws_instance" "example1" { }
      resource "aws_instance" "example" { }
      """.trimIndent())
    completion.fixture.configureByText("main.tf", """
      module "ec2_instance" {
        source         = "./modules/compute"
        security_group = module.web_security_group.security_group_id
        public_subnets = module.vpc.public_subnets
      }
      
      moved {
        from = aws_instance.example
        to = module.ec2_instance.aws<caret>
      }
      
      """.trimIndent())
    completion.fixture.testCompletionVariants("main.tf", "aws_instance.example", "aws_instance.example1")
  }

  @Test
  fun testOfficialResourcesVariants() {
    completion.fixture.configureByText("main.tf", """ 
      resource "aws_ec2_host<caret>"
      """.trimIndent())
    val lookupElements = completion.fixture.complete(CompletionType.BASIC, 1)
    assertEquals(2, lookupElements.size)

    val lookupStrings = lookupElements.map { element ->
      val resourceType = element.`object` as ResourceType
      val name = resourceType.type
      val provider = resourceType.provider.fullName
      "$name $provider"
    }.toList()

    assertEquals(listOf("aws_ec2_host hashicorp/aws", "awscc_ec2_host hashicorp/awscc"), lookupStrings)
  }

  @Test
  fun testAllResourcesVariants() {
    completion.fixture.configureByText("main.tf", """ 
      resource "aws_ec2_host<caret>"
      """.trimIndent())
    val lookupElements = completion.fixture.complete(CompletionType.BASIC, 2)

    val lookupStrings = lookupElements.map { element ->
      val resourceType = element.`object` as ResourceType
      val name = resourceType.type
      val provider = resourceType.provider.fullName
      "$name $provider"
    }.toList()
    assertEquals(
      listOf("aws_ec2_host figma/aws", "aws_ec2_host hashicorp/aws", "aws_ec2_host isometry/faws",
             "aws_ec2_host msalman899/aws", "awscc_ec2_host hashicorp/awscc"),
      lookupStrings
    )
  }

  @Test
  fun testTerraformBlockCompletion() {
    completion.fixture.configureByText("main.tf", """
      terraform {
        <caret>
      }
    """.trimIndent())
    completion.fixture.testCompletionVariants("main.tf", "backend", "cloud", "experiments", "provider_meta", "required_providers",
                                     "required_version")
  }

  @Test
  fun testTerraformBlockCompletionBackend() {
    completion.fixture.configureByText("main.tf", """
      terraform {
        backend "<caret>" {}
      }
    """.trimIndent())
    val model = globalModel
    val backends = model.backends.map { it.type }.toTypedArray()
    completion.fixture.testCompletionVariants("main.tf", *backends)
  }

  @Test
  fun testAllEphemeralResourcesCompletion() {
    val matcher = completion.getPartialMatcher(collectTypeNames<EphemeralType>())

    completion.doBasicCompletionTest("ephemeral \"<caret>\"", matcher)
    completion.doBasicCompletionTest("ephemeral \"<caret>\" \"test_name\"", matcher)
    completion.doBasicCompletionTest("ephemeral \"<caret>\" \"test_name\" {}", matcher)
    completion.doBasicCompletionTest("ephemeral \"<caret>\" \"test_name\"\n{}", matcher)
  }

  @Test
  fun testEphemeralPropertiesCompletion() {
    completion.doBasicCompletionTest(
      """
        ephemeral "test_ephemeral" "test_name" { <caret> }
        """.trimIndent(), 5, "depends_on", "count", "for_each", "provider", "lifecycle"
    )

    completion.doBasicCompletionTest(
      "ephemeral \"azurerm_key_vault_certificate\" \"example\" { <caret> }",
      "name", "key_vault_id", "version"
    )
    completion.doBasicCompletionTest(
      "ephemeral \"google_service_account_id_token\" \"test1\" { <caret> }",
      "target_audience", "target_service_account", "delegates", "include_email"
    )
    completion.doBasicCompletionTest(
      "ephemeral \"aws_ssm_parameter\" \"test2\" { <caret> }",
      "arn", "with_decryption"
    )
  }

  @Test
  fun testEphemeralExpressionCompletion() {
    completion.doBasicCompletionTest(buildEphemeralTestText("ephemeral.<caret>"), 2, "aws_kms_secrets", "kubernetes_token_request_v1")
    completion.doBasicCompletionTest(buildEphemeralTestText("ephemeral.aws_kms_secrets.<caret>"), 2, "test1", "test2")
    completion.doBasicCompletionTest(buildEphemeralTestText("ephemeral.kubernetes_token_request_v1.<caret>"), 1, "test3")

    completion.doBasicCompletionTest(buildEphemeralTestText("ephemeral.aws_kms_secrets.test2.<caret>"), "plaintext")
    completion.doBasicCompletionTest(buildEphemeralTestText("ephemeral.kubernetes_token_request_v1.test3.<caret>"), "token")
  }

  private fun buildEphemeralTestText(expression: String): String = String.format(
    """
      ephemeral "aws_kms_secrets" "test1" {}
      ephemeral "aws_kms_secrets" "test2" {}
      ephemeral "kubernetes_token_request_v1" "test3" {}
        
      resource "aws_secretsmanager_secret_version" "db_password" {
        secret_id = %s
      }
    """.trimIndent(), expression
  )

  @Test
  fun testAllActionCompletion() {
    val matcher = completion.getPartialMatcher(collectTypeNames<ActionType>())

    completion.doBasicCompletionTest("action \"<caret>\"", matcher)
    completion.doBasicCompletionTest("action \"<caret>\" \"example\"", matcher)
    completion.doBasicCompletionTest("action \"<caret>\" \"example\" {}", matcher)
    completion.doBasicCompletionTest("action \"<caret>\" \"example\"\n{}", matcher)
  }

  @Test
  fun testActionPropertiesCompletion() {
    completion.doBasicCompletionTest("action \"test_action\" \"example\" { <caret> }", 4, "config", "count", "for_each", "provider")

    completion.doBasicCompletionTest("""
      action "aws_lambda_invoke" "example" {
        config {
          function_name = "123456789012:function:my-function:1"
          <caret>
        }
      }
    """.trimIndent(), Matcher.and(
      Matcher.all("payload", "client_context", "invocation_type", "log_type", "qualifier", "region"),
      Matcher.not("function_name"))
    )

    completion.doBasicCompletionTest("""
      action "local_command" "bash_example" {
        config { <caret> }
      }
    """.trimIndent(), "command", "arguments", "stdin", "working_directory")
  }

  @Test
  fun testCompletionInActionTriggerBlock() {
    completion.doBasicCompletionTest("""
      resource "aws_lambda_function" "example" {
        lifecycle {
          action_trigger {
            events = [after_create]
            actions = [action.<caret>]
          }
        }
      }
      
      action "aws_lambda_invoke" "invoke_primary" { }
      action "local_command" "bash_example" { }
    """.trimIndent(), "aws_lambda_invoke", "local_command")

    completion.doBasicCompletionTest("""
      resource "aws_lambda_function" "example" {
        lifecycle {
          action_trigger {
            events = [after_create]
            actions = [action.aws_lambda_invoke.<caret>]
          }
        }
      }

      action "aws_lambda_invoke" "invoke_primary" { }
      action "aws_lambda_invoke" "invoke_secondary" { }
      action "local_command" "bash_example" { }
    """.trimIndent(), Matcher.and(Matcher.all("invoke_primary", "invoke_secondary"),
                                  Matcher.not("bash_example", "non_existing_action"))
    )
  }

  @Test
  fun testRequiredProvidersCompletion() {
    val matcher = completion.getPartialMatcher(collectBundledProviders())

    completion.doBasicCompletionTest("terraform { required_providers { <caret> } }", matcher)
    completion.doBasicCompletionTest(
      """
        terraform {
          required_providers {
            <caret>
          }
        }
      """.trimIndent(), "aws", "azurerm", "google", "kubernetes", "alicloud", "oci"
    )

    completion.doBasicCompletionTest("""
      terraform {
        required_providers {
          aws = {
            <caret>
          }
        }
      }
    """.trimIndent(), 3, "source", "version", "configuration_aliases")
  }

  @Test
  fun testRequiredProvidersCompletionAfterProperty() {
    completion.doBasicCompletionTest("""
      terraform {
        required_providers {
          aws = {
            source = "hashicorp/aws"
            <caret>
          }
        }
      }
    """.trimIndent(), 2, "version", "configuration_aliases")

    completion.doBasicCompletionTest("""
      terraform {
        required_providers {
          aws = {
            source = "hashicorp/aws"
            version = "~> 3.0"
            <caret>
          }
        }
      }
    """.trimIndent(), 1, "configuration_aliases")
  }

  @Test
  fun testSelfReferenceInPostCondition() {
    completion.doBasicCompletionTest(
      """
      resource "aws_instance" "example" {
        instance_type = "t2.micro"
        ami           = "ami-abc123"

        lifecycle {
          postcondition {
            condition     = self.<caret> == "running"
            error_message = "EC2 instance must be running."
          }
        }
      }
    """.trimIndent(),
      "arn", "id", "instance_state", "password_data", "public_ip")
  }

  @Test
  fun testNoCompletionsForEmptyDefaults() {
    completion.doBasicCompletionTest("resource \"aws_instance\" \"test\" { ami = \"<caret>\" }", 0)
    completion.doBasicCompletionTest("""
      data "aws_eks_addon" "instance" {
        addon_name   = ""
        cluster_name = "<caret>"
      }
    """.trimIndent(), 0)
  }

  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()

    private val TfRootBlockKeywords = TfTypeModel.getAllRootBlocks(TerraformFileType).map { it.literal }

    fun collectBundledProviders(): List<String> = globalModel.allProviders().filter { it.tier in ProviderTier.PreferedProviders }
      .map { it.type }
      .sorted()
      .take(ENTRIES_LIST_SIZE)
      .toList()


    fun assertNoTfRootBlocks(
      fileExtension: String,
      completionVariants: List<String>,
      commonRootBlocks: List<String> = emptyList(),
    ) {
      val unexpectedBlocks = TfRootBlockKeywords.filter { it in completionVariants && it !in commonRootBlocks }
      assertTrue(
        unexpectedBlocks.isEmpty(),
        "These Terraform-only root blocks should not appear in $fileExtension file: $unexpectedBlocks"
      )
    }
  }
}

internal const val ENTRIES_LIST_SIZE = 900
internal const val COMPLETION_VARIANTS_LIMIT = (ENTRIES_LIST_SIZE + 100) * 2
