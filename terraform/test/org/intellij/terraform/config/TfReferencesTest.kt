// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.impl.PsiMultiReference
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.findAllReferencesByText
import com.intellij.testFramework.findReferenceByText
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.asSafely
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.inspection.TfIncorrectVariableTypeInspection
import org.intellij.terraform.config.patterns.TfPsiPatterns
import org.intellij.terraform.hcl.psi.HCLBlock
import org.intellij.terraform.hcl.psi.HCLIdentifier
import org.intellij.terraform.hcl.psi.HCLProperty
import org.intellij.terraform.hcl.psi.HCLStringLiteral
import org.intellij.terraform.hcl.psi.getNameElementUnquoted
import org.intellij.terraform.hil.inspection.HILUnknownResourceTypeInspection
import org.intellij.terraform.hil.inspection.HILUnresolvedReferenceInspection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertIterableEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
class TfReferencesTest {

  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun forEachOnObject() {
    myFixture.configureByText("main.tf", """
      locals {
        virtual_machines = [
          {
            ip_address = "10.0.0.1"
            name       = "vm-1"
          },
          {
            ip_address = "10.0.0.1"
            name       = "vm-2"
          }
        ]
      }

      resource "example" "example" {
        for_each = {
        for index, vm in local.virtual_machines :
        vm.name => vm
        }
        name       = each.value.name
        ip_address = each.value.ip_<caret>address
      }
    """.trimIndent())
    val ref = myFixture.getReferenceAtCaretPosition()!!
    assertResolvedNames(ref, "ip_address", "ip_address")
  }

  @Test
  fun forEachOnObjectNonRecursive() {
    myFixture.enableInspections(HILUnresolvedReferenceInspection::class.java)
    myFixture.configureByText("main.tf", """
      locals {
        vm = [
          {
            ip_address = "10.0.0.1"
            name       = "vm-1"
          },
          {
            ip_address = "10.0.0.1"
            name       = "vm-2"
          }
        ]
      }

      resource "example" "example" {
        for_each = {
        for index, vm in local.vm :
        vm.name => vm
        }
        name       = each.value.name
        ip_address = each.value.ip_<caret>address
      }
    """.trimIndent())
    val ref = myFixture.getReferenceAtCaretPosition()!!
    assertResolvedNames(ref, "ip_address", "ip_address")
    myFixture.checkHighlighting()
  }

  @Test
  fun checkSoeInResolve() {
    myFixture.enableInspections(HILUnresolvedReferenceInspection::class.java)
    myFixture.configureByText("main.tf", """
        locals {
          myprop = toset(
           [for elem in var.my_var.elem : elem.field]
          )
          another = var.<error descr="Unresolved reference unresolved">unresolved</error>
        }
        
        variable "my_var" {
          type = object({
            elem = list(object({
              field = string
            }))
          })
        }
    """.trimIndent())
    myFixture.checkHighlighting()
  }

  @Test
  fun checkSoeInForNamesakes() {
    myFixture.enableInspections(HILUnresolvedReferenceInspection::class.java)
    myFixture.configureByText("main.tf", """
      locals {s = {}}
      result = [for s in local.s.<error descr="Unresolved reference unresolved">unresolved</error> : s]
    """.trimIndent())
    myFixture.checkHighlighting()
  }

  private fun assertResolvedNames(ref: PsiReference, vararg names: String?) {

    fun asAssertString(elt: PsiElement?): String? = elt.asSafely<HCLProperty>()?.name ?: elt?.toString()

    ProgressManager.getInstance().executeProcessUnderProgress(
      {
        runReadActionBlocking {
          when (ref) {
            is PsiMultiReference ->
              ref.references.map { ref ->
                ref.resolve().also { if (ref.isSoft.not()) assertNotNull(it, "reference $ref should be resolved") }
              }.map(::asAssertString).toList()
            is PsiPolyVariantReference ->
              ref.multiResolve(false).map { (it.element as HCLProperty).name }.toList()
            else ->
              listOf(asAssertString(ref.resolve()))
          }
        }.let { strings ->
          assertIterableEquals(names.toList(), strings)
        }
      }, EmptyProgressIndicator())
  }

  @Test
  fun forEachOnInst() {
    myFixture.configureByText("main.tf", """
      locals {
        insts = {
          aa = 1
          bb = 2
          cc = 3
        }
      }

      resource "aws_instance" "example" {
        for_each = local.insts
        ami = each.value.a<caret>a
      }
    """.trimIndent())
    val ref = myFixture.getReferenceAtCaretPosition()!!
    assertResolvedNames(ref, "aa")
  }

  @Test
  fun forEachNestedProperty() {
    val file = myFixture.configureByText("main.tf", """
      resource "aws_instance" "resource-name-test0" {
        for_each = {"vm1" = { type = "t2.micro", ami = "ami-052efd3df9dad4825", name = "resource-terraform-test0" }}
        ami           = each.value.ami
        instance_type = each.value.type
        tags = {
          Name = each.value.name
        }
      }
    """.trimIndent())

    runReadActionBlocking {
      assertResolvedNames(file.findReferenceByText("each.value.ami", -1), "ami")
      assertResolvedNames(file.findReferenceByText("each.value.type", -1), "type")
      assertResolvedNames(file.findReferenceByText("each.value.name", -1), "name")
    }
  }

  @Test
  fun forGenerator() {
    myFixture.configureByText("main.tf", """
      locals {      
          bar = [
              for i in range(0,1):
              {
                  name: "value",
              }
          ]
      }

      output "server" {
          value = local.bar[*].na<caret>me 
      }
    """.trimIndent())
    val ref = myFixture.getReferenceAtCaretPosition()!!
    assertResolvedNames(ref, "name")
  }

  @Test
  fun forGeneratorWithArrow() {
    val file = myFixture.configureByText("main.tf", """
      resource "aws_route53_record" "example" {
        for_each = {
        for dvo in aws_acm_certificate.example.domain_validation_options : dvo.domain_name => {
          name   = dvo.resource_record_name
          record = dvo.resource_record_value
          type   = dvo.resource_record_type
        }
        }

        allow_overwrite = true
        name            = each.value.name
        records         = [each.value.record]
        ttl             = 60
        type            = each.value.type
        zone_id         = data.aws_route53_zone.example.zone_id
      }
    """.trimIndent())

    runReadActionBlocking {
      assertResolvedNames(file.findReferenceByText("each.value.name", -1), "name")
      assertResolvedNames(file.findReferenceByText("each.value.record", -1), "record")
      assertResolvedNames(file.findReferenceByText("each.value.type", -1), "type")
    }
  }

  @Test
  fun nestedLoopsResolve() {
    val file = terraformFIle("""for user in local.users : [
            {
              name : user.username
              els : [for p in user.innerarr : p.name1]
            }
          ]""")

    runReadActionBlocking {
      assertResolvedNames(file.findReferenceByText("user.username", -1), "username")
      assertResolvedNames(file.findReferenceByText("user.innerarr", -1), "innerarr")
      assertResolvedNames(file.findReferenceByText("p.name1", -1), "name1")
    }
  }

  @Test
  fun loopVariableCompletion() {
    terraformFIle("""for user in local.users : [
            {
              name : <caret>
            }
          ]""")

    assertThat(myFixture.getCompletionVariants("main.tf")!!).contains("user")
  }

  @Test
  fun loopVariableSelectCompletion() {
    terraformFIle("""for user in local.users : [
            {
              name : user.<caret>
            }
          ]""")

    val completionVariants = myFixture.getCompletionVariants("main.tf")!!
    assertThat(completionVariants).contains("username")
    assertThat(completionVariants).doesNotContain("user")
    assertThat(completionVariants).doesNotContain("name1", "name2", "aa", "key1")
  }

  @Test
  fun nonLoopVariableSelectCompletion() {
    terraformFIle("""local.users.<caret>""")
    val completionVariants = myFixture.getCompletionVariants("main.tf")!!
    assertThat(completionVariants).contains("aa")
    assertThat(completionVariants).doesNotContain("name1", "name2", "key1", "username", "innerarr")
  }

  @Test
  fun loopVariableNestedCompletion() {
    terraformFIle("""for user in local.users : [
            {
              name : user.username
              els : [for p in user.<caret>]
            }
          ]""")

    val completionVariants = myFixture.getCompletionVariants("main.tf")!!
    assertThat(completionVariants).contains("innerarr")
  }

  @Test
  fun loopVariableNestedSelectCompletion() {
    terraformFIle("""for user in local.users : [
            {
              name : user.username
              els : [for p in user.innerarr : p.<caret>]
            }
          ]""")

    val completionVariants = myFixture.getCompletionVariants("main.tf")!!
    assertThat(completionVariants).contains("name1")
    assertThat(completionVariants).doesNotContain("username")
  }

  private fun terraformFIle(loop: String): PsiFile = myFixture.configureByText("main.tf", """
        locals {
          users = {
            aa : {
              username = "aaa"
              innerarr = {
                key1 : {
                  name1 = 1
                  name2 = 2
                }
              }
            }
          }
        }
        
        locals {
          policies = [
            $loop
          ]
        }
      """.trimIndent())

  @Test
  fun forItemString() {
    myFixture.enableInspections(HILUnknownResourceTypeInspection::class.java)
    val file = myFixture.configureByText("main.tf", """
        locals {
          object_items = [
            {
              aa = "1"
              b = "2"
            },
            {
              aa = "3"
              b = "4"
            }
          ]
          as_list_non_string = [
          for item in local.object_items : item.aa
          ]
          as_map = {
          for item in local.object_items : "key-$DLR{item.aa}" => "value-$DLR{item.b}" 
          }
          as_list = [
          for item in local.object_items : "just-$DLR{item.aa}-and-unresolved$DLR{<warning descr="Unknown resource type">unresolved</warning>.aa}"
          ]

          list_items = [["a"], ["b"], ["c"]]
          as_list2 = [
          for item in local.list_items : "text-$DLR{item[0]}"
          ]
        }
    """.trimIndent())
    myFixture.checkHighlighting()
    for (psiReference in runReadActionBlocking { file.findAllReferencesByText("item.aa", -1).toList() }.also { assertEquals(3, it.size) }) {
      assertResolvedNames(psiReference, "aa", "aa")
    }
  }

  @Test
  fun forItemStringCompletion() {
    myFixture.enableInspections(HILUnknownResourceTypeInspection::class.java)
    myFixture.configureByText("main.tf", """
      locals {
        object_items = [
          {
            aa = "1"
            b = "2"
          },
          {
            aa = "3"
            b = "4"
          }
        ]
        as_list_non_string = [
        for item in local.object_items : item.aa
        ]
        as_map = {
        for item in local.object_items : "key-$DLR{item.<caret>}" => "value-$DLR{item.b}" 
        }
      }
    """.trimIndent())

    val completionVariants = myFixture.getCompletionVariants("main.tf")!!
    assertThat(completionVariants).contains("aa")
  }

  @Test
  fun listOfObjectTypeVariableForEach() {
    myFixture.enableInspections(HILUnknownResourceTypeInspection::class.java, HILUnresolvedReferenceInspection::class.java)
    val file = myFixture.configureByText("main.tf", """
      variable "my_var" {
        type = list(
          object({
            f1 = string,
            f2 = string,
            f3 = string,
            f4 = string,
          })
        )
        default = []
      }

      resource "usage" "example" {
        for_each = {for each in var.my_var : each.<caret>f1 => each}
        u1 = each.value.f2
      }
    """.trimIndent())

    myFixture.checkHighlighting()
    runReadActionBlocking { assertResolvedNames(file.findReferenceByText("each.f1", -1), "f1", null) }
    val psiReference = runReadActionBlocking { file.findReferenceByText("each.value.f2", -1) }
    assertResolvedNames(psiReference, "f2")

    val completionVariants = myFixture.getCompletionVariants("main.tf")!!
    assertThat(completionVariants).contains("f1", "f2", "f3", "f4")
  }

  @Test
  fun reassignedInputVariable() {
    myFixture.enableInspections(HILUnknownResourceTypeInspection::class.java, HILUnresolvedReferenceInspection::class.java)
    val file = myFixture.configureByText("main.tf", """
      variable "input_variable" {
        type = object({
          attribute_one = string
          attribute_two = string
          attribute_three = string
        })
      }
      
      locals {
         local_variable = var.input_variable
      }
      
      resource "my_resource" "example" {
         argument_key = local.local_variable.<caret>attribute_one
      }
    """.trimIndent())

    myFixture.checkHighlighting()
    runReadActionBlocking { assertResolvedNames(file.findReferenceByText("local_variable.attribute_one", -1), "attribute_one") }

    val completionVariants = myFixture.getCompletionVariants("main.tf")!!
    assertThat(completionVariants).contains("attribute_one", "attribute_three", "attribute_two")
  }

  @Test
  fun nestedTypesCompletion() {
    myFixture.enableInspections(HILUnknownResourceTypeInspection::class.java, HILUnresolvedReferenceInspection::class.java)
    val file = myFixture.configureByText("main.tf", """
        variable "context" {
          type = object({
            env     = string
            service = object({
              name      = string
              role_name = string
            })
          })
        }
        
        output "service_name" {
          value = var.context.service.<caret>name
        }
    """.trimIndent())

    myFixture.checkHighlighting()
    runReadActionBlocking { assertResolvedNames(file.findReferenceByText("service.name", -1), "name") }

    val completionVariants = myFixture.getCompletionVariants("main.tf")!!
    assertThat(completionVariants).contains("name", "role_name")
  }

  @Test
  fun variableTypesSOE() {
    myFixture.enableInspections(TfIncorrectVariableTypeInspection::class.java)
    myFixture.configureByText("main.tf", """
      variable "input_variable" {
        type = list(object({
          attribute_one   = string
          attribute_two   = string
          attribute_three = string
        }))
      
        default = <warning>{
          attribute_one   = "test"
          attribute_two   = var.input_variable
          attribute_three = "test3"
        }</warning>
      
      }
      
      locals {
        local_variable = var.input_variable.attribute_two
      }
    """.trimIndent())
    myFixture.checkHighlighting()

  }

  @Test
  fun testResolveResourceFromOtherModuleInImportBlock() {
    myFixture.addFileToProject("submodule/sub.tf", """
      resource "MyType" "MyName" {}
      """)
    myFixture.configureByText("main.tf", """
      import {
        id = "terraform"
        to = module.submodule.MyType.My<caret>Name
      }
      
      module "submodule" {
        source = "./submodule"
      }
      """)
    myFixture.checkHighlighting()
    val targetResource = runReadActionBlocking {
      myFixture.file.findElementAt(myFixture.caretOffset)
        ?.parentOfType<HCLIdentifier>()
        ?.reference
        ?.resolve()
    }
    assertInstanceOf(HCLBlock::class.java, targetResource)
    targetResource as HCLBlock
    runReadActionBlocking {
      assertEquals("MyName", targetResource.name)
      assertEquals("sub.tf", targetResource.containingFile.name)
    }
  }

  @Test
  fun testResolveOutputBlock() {
    myFixture.enableInspections(HILUnknownResourceTypeInspection::class.java, HILUnresolvedReferenceInspection::class.java)
    val file = myFixture.configureByText("main.tf", """
      output "output_structure" {
        value = {
          name = "aws_lambda_function.function.function_name"
          arn = "aws_lambda_function.function.arn"
        
          nested_field = {
            field1 = false
            field2 = "some_string"
          }
        }
      }
  
      module "foo" {
        source = "./"
      }
      
      resource "test_instance" "x" {
        some_attribute = module.foo.output_structure.<caret>arn
      }
    """.trimIndent())

    myFixture.checkHighlighting()
    runReadActionBlocking { assertResolvedNames(file.findReferenceByText("output_structure.arn", -1), "arn") }
    assertThat(myFixture.getCompletionVariants("main.tf")!!).contains("arn", "name", "nested_field")
  }

  @Test
  fun testResolveResourceFromMovedBlock() {
    myFixture.addFileToProject("modules/compute/main.tf", """ 
      resource "aws_instance" "example1" { }
            
      resource "aws_instance" "example" { }
      """)
    myFixture.configureByText("main.tf", """
      module "ec2_instance" {
        source         = "./modules/compute"
        security_group = module.web_security_group.security_group_id
        public_subnets = module.vpc.public_subnets
      }
            
      moved {
        from = aws_instance.example
        to = module.ec2_instance.aws_instance.example<caret>1
      }
      """)

    myFixture.checkHighlighting()
    val targetResource = runReadActionBlocking {
      myFixture.file.findElementAt(myFixture.caretOffset)
        ?.parentOfType<HCLIdentifier>()
        ?.reference
        ?.resolve()
    }
    assertInstanceOf(HCLBlock::class.java, targetResource)

    targetResource as HCLBlock
    runReadActionBlocking {
      assertEquals("example1", targetResource.name)
      assertEquals("main.tf", targetResource.containingFile.name)
    }
  }

  @Test
  fun testResolveActionBlock() {
    myFixture.enableInspections(HILUnresolvedReferenceInspection::class.java)
    myFixture.configureByText("main.tf", """
      resource "terraform_data" "test" {
        lifecycle {
          action_trigger {
            events  = [after_create]
            actions = [action.local_command.bash_<caret>example]
          }
        }
      }
      action "local_command" "bash_example" { }
    """.trimIndent())

    myFixture.checkHighlighting()
    val targetAction = runReadActionBlocking {
      myFixture.file.findElementAt(myFixture.caretOffset)
        ?.parentOfType<HCLIdentifier>()
        ?.reference
        ?.resolve()
    }
    assertInstanceOf(HCLBlock::class.java, targetAction)

    targetAction as HCLBlock
    runReadActionBlocking {
      assertEquals("local_command", targetAction.getNameElementUnquoted(1))
      assertEquals("bash_example", targetAction.name)
    }
  }

  @Test
  fun testResolveKeyOfProperty() {
    val file = myFixture.configureByText("main.tf", """
      locals {
        dev  = "dev"
        test = "test"

        ips = {
          (local.dev) = "127.0.0.2"
          "${DLR}{local.test}" = "127.0.0.3"
        }
      }
    """.trimIndent())

    runReadActionBlocking {
      assertResolvedNames(file.findReferenceByText("local.dev", -1), "dev")
      assertResolvedNames(file.findReferenceByText("local.test", -1), "test")
    }
  }

  @Test
  fun testResolveRequiredProperty() {
    myFixture.configureByText("main.tf", """
      terraform {
        required_providers {
          aws = {
            source  = "hashicorp/aws"
            version = "~> 5.0"
          }
          azurerm = {
            source  = "hashicorp/azurerm"
            version = "~> 3.0"
          }
        }
      }

      provider "aws<caret>" {
        region  = "us-east-1"
        profile = "default"
      }
      provider "azurerm" {
        features {}
      }
    """.trimIndent())

    myFixture.checkHighlighting()
    val requiredPropertyReference = myFixture.getReferenceAtCaretPosition()
    assertNotNull(requiredPropertyReference)

    val requiredProvider = runReadActionBlocking {
      requiredPropertyReference?.resolve() as? HCLProperty
                             ?: throw AssertionError("Expected HCLProperty, got ${requiredPropertyReference?.javaClass}")
    }
    runReadActionBlocking {
      assertEquals("aws", requiredProvider.name)

      val requiredProviderBlock = requiredProvider.parentOfType<HCLBlock>()
      assertTrue(TfPsiPatterns.TfRequiredProvidersBlock.accepts(requiredProviderBlock))
    }
  }

  @Test
  fun testResolveAliasedProviderInResource() {
    myFixture.enableInspections(HILUnresolvedReferenceInspection::class.java)
    myFixture.configureByText("main.tf", """
      provider "aws" { }
      
      provider "aws" {
        alias = "global_region"
      }

      resource "aws_eks_addon" "test" {
        provider = aws.global_<caret>region
      }
    """.trimIndent())

    myFixture.checkHighlighting()
    val reference = myFixture.getReferenceAtCaretPosition()
    assertNotNull(reference, "Expected a reference on the aliased provider")

    val providerBlock = runReadActionBlocking {
      reference?.resolve() as? HCLBlock
                          ?: throw AssertionError("Expected HCLBlock, got ${reference?.javaClass}")
    }
    assertEquals("provider", providerBlock.getNameElementUnquoted(0))
    runReadActionBlocking {
      assertEquals("aws", providerBlock.getNameElementUnquoted(1))
      assertEquals("global_region", (providerBlock.`object`?.findProperty("alias")?.value as? HCLStringLiteral)?.value)
    }
  }

  @Test
  fun testResolveAliasedProviderInModule() {
    myFixture.enableInspections(HILUnresolvedReferenceInspection::class.java)
    myFixture.addFileToProject("example/dir/providers.tf", """provider "aws" { alias = "global" }""".trimIndent())
    myFixture.configureByText("main.tf", """
      provider "aws" { }

      provider "aws" {
        alias = "usw3"
      }

      module "example" {
        source    = "./example/dir"
        providers = {
          aws.global = aws.usw<caret>3
        }
      }
    """.trimIndent())

    myFixture.checkHighlighting()
    val reference = myFixture.getReferenceAtCaretPosition()
    assertNotNull(reference, "Expected a reference on the aliased provider")

    val providerBlock = runReadActionBlocking {
      reference?.resolve() as? HCLBlock
                          ?: throw AssertionError("Expected HCLBlock, got ${reference?.javaClass}")
    }
    assertEquals("provider", providerBlock.getNameElementUnquoted(0))
    runReadActionBlocking {
      assertEquals("aws", providerBlock.getNameElementUnquoted(1))
      assertEquals("usw3", (providerBlock.`object`?.findProperty("alias")?.value as? HCLStringLiteral)?.value)
    }
  }

  @Test
  fun testResolveModuleProviderToConfigurationAlias() {
    myFixture.enableInspections(HILUnresolvedReferenceInspection::class.java)
    myFixture.addFileToProject("example/dir/providers.tf", """
      terraform {
        required_providers {
          aws = {
            source                = "hashicorp/aws"
            configuration_aliases = [aws.east_region]
          }
        }
      }
    """.trimIndent())
    myFixture.configureByText("main.tf", """
      provider "aws" {}

      module "example" {
        source    = "./example/dir"
        providers = {
          aws.east<caret>_region = aws
        }
      }
    """.trimIndent())

    myFixture.checkHighlighting()
    val reference = runReadActionBlocking { myFixture.getReferenceAtCaretPosition() }
    assertNotNull(reference, "Expected a reference on the aliased provider key")

    val resolved = runReadActionBlocking {
      reference?.resolve()
                     ?: throw AssertionError("'aws.east_region' should resolve to the child module's configuration_aliases entry")
    }
    runReadActionBlocking { assertEquals("aws.east_region", resolved.text) }
  }

  private val DLR = "$"
}
