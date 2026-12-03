// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.hil;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.config.HclCompletionFixture;
import org.intellij.terraform.config.HclCompletionFixture.Matcher;
import org.intellij.terraform.config.codeinsight.TfCompletionUtil;
import org.intellij.terraform.config.model.TfFunction;
import org.intellij.terraform.config.model.TypeModelProvider;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.SortedSet;
import java.util.TreeSet;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.assertj.core.api.BDDAssertions.then;
import static org.intellij.terraform.config.HclCompletionFixtureKt.hclCompletionFixture;

@TestApplication
public class HILCompletionTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<HclCompletionFixture> completionFixture = hclCompletionFixture(projectFixture, "a.tf", HILLanguage.INSTANCE);

  @Test
  public void testMethodCompletion_BeginOnInterpolation() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("a='${<caret>}'", completion.getPartialMatcher(getGlobalAvailable()));
  }

  @Test
  public void testMethodCompletion_AsParameter() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("a='${foo(<caret>)}'", completion.getPartialMatcher(getGlobalAvailable()));
    completion.doBasicCompletionTest("a='${foo(true,<caret>)}'", completion.getPartialMatcher(getGlobalAvailable()));
  }

  @NotNull
  private static SortedSet<String> getGlobalAvailable() {
    final TreeSet<String> result = new TreeSet<>();
    final Collection<TfFunction> functions = TypeModelProvider.getGlobalModel().getFunctions();
    for (TfFunction function : functions) {
      result.add(function.getName());
    }
    result.addAll(TfCompletionUtil.INSTANCE.getGlobalScopes());
    return result;
  }

  @Test
  public void testNoMethodCompletion_InSelect() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("a='${foo.<caret>}'", 0);
  }

  @Test
  public void testSimpleVariableNoCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("a='${var.<caret>}'", 0);
  }

  @Test
  public void testSimpleVariableCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("variable 'x' {}\na='${var.<caret>}'", 1, "x");
  }

  @Test
  public void testSimpleVariableDefaultCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("variable 'x' {default={a=true b=false}}\nfoo='${var.<caret>}'", 1, "x");
  }

  @Test
  public void testSimpleVariableCompletionXY() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("variable 'x' {}\nvariable 'y' {}\na='${var.<caret>}'", 2, "x", "y");
  }

  @Test
  public void testSimpleVariableCompletionConcat() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("variable 'x' {}\nvariable 'y' {}\na='${concat(var.<caret>)}'", 2, "x", "y");
  }

  @Test
  public void testMappingVariableCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("variable 'x' {default={a=true b=false}}\nfoo='${var.x.<caret>}'", 2, "a", "b");
  }

  @Test
  public void testMappingVariableUsingTypeCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("variable 'x' {type=object({a=bool, b=bool})}\nfoo='${var.x.<caret>}'", 2, "a", "b");
  }

  @Test
  public void testMappingVariableUsingTypeCompletionTuple() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("variable 'x' {type=tuple([object({a=bool, b=bool})])}\nfoo='${var.x[0].<caret>}'", 2, "a", "b");
  }

  @Test
  public void testSelfReferenceCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest(
      """
        resource "azurerm_resource_group" "x" {
          location = ""
          name     = ""
        
          provisioner "file" {
            connection {
              type = "${self.<caret>}"
            }
          }
        }""", "id");
  }

  @Test
  public void testSelfReferenceCompletionAwsProvisioner() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest(
      """
        resource "aws_instance" "web" {
          provisioner "local-exec" {
            command = "echo The server's IP address is ${self.private<caret>}"
          }
        }""", "private_ip");
  }

  @Test
  public void testSelfReferenceCompletionAbracadabra() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'abracadabra' 'x' {file = '${self.<caret>}'", 0);
  }

  @Test
  public void testResourceNoForEachCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'null_resource' 'x' { id = \"${<caret>}\"}", Matcher.not("each"));
  }

  @Test
  public void testResourceForEachCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'null_resource' 'x' { for_each={}\n id = \"${<caret>}\"}", "each");
  }

  @Test
  public void testResourceForEachCompletionEachValues() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'null_resource' 'x' { for_each={}\n id = \"${each.<caret>}\"}", 2, "key", "value");
  }

  @Test
  public void testPathCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("a='${path.<caret>}'", "cwd", "module", "root");
  }

  @Test
  public void testCountCompletionAfterCount() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'y' 'x' {count = 2 source='${count.<caret>}'", 1, "index");
  }

  @Test
  public void testCountCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'y' 'x' {source='${count.<caret>}'", 1, "index");
  }

  @Test
  public void testCountCompletionPlusOne() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'y' 'x' {count = 2 source='${count.<caret> + 1}'", 1, "index");
  }

  @Test
  public void testCountCompletionDataAfterCount() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'y' 'x' {count = 2 source='${count.<caret>}'", 1, "index");
  }

  @Test
  public void testCountCompletionData() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'y' 'x' {source='${count.<caret>}'", 1, "index");
  }

  @Test
  public void testCountCompletionDataPlusOne() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'y' 'x' {count = 2 source='${count.<caret> + 1}'", 1, "index");
  }

  @Test
  public void testModuleScopeCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("module 'ref' {source = './child'} foo='${<caret>}'", "module");
  }

  @Test
  public void testModuleNameCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("module 'ref' {source = './child'} foo='${module.<caret>}'", 1, "ref");
  }

  @Test
  public void testModuleInputNotCompleted() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("module 'ref' {source = './child' x=true} foo='${module.ref.<caret>}'", 0);
  }

  //<editor-fold desc="Resource completion">
  @Test
  public void testResourceTypeCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {} foo='${<caret>}'", "res_a");
    completion.doBasicCompletionTest("resource 'res_a' 'b' {} foo='${concat(<caret>)}'", "res_a");
  }

  @Test
  public void testResourceNameCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {} foo='${res_a.<caret>}'", "b");
  }

  @Test
  public void testResourceNameCompletionConcat() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {} foo='${concat(res_a.<caret>)}'", "b");
  }

  @Test
  public void testResourceNameCompletionData() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {}\ndata 'data_a' 'c' {}\n foo='${res_a.<caret>}'",
                          Matcher.and(Matcher.all("b"), Matcher.not("c")));
  }

  @Test
  public void testResourcePropertyCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${res_a.b.<caret>}'", "count", "x");
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${concat(res_a.b.<caret>)}'", "count", "x");
  }

  @Test
  public void testResourcePropertyCompletionAfterNumber() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${res_a.b.1.<caret>}'", "count", "x");
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${concat(res_a.b.1.<caret>)}'", "count", "x");
  }

  @Test
  public void testResourcePropertyCompletionAfterStar() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${res_a.b.*.<caret>}'", "count", "x");
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${concat(res_a.b.*.<caret>)}'", "count", "x");
  }

  @Test
  public void testResourcePropertyCompletionAfterQuotedStar() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${res_a.b.\"*\".<caret>}'", "count", "x");
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${concat(res_a.b.\"*\".<caret>)}'", "count", "x");
  }

  @Test
  public void testResourcePropertyCompletionQuotedResourceName() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${res_a.\"b\".<caret>}'", 0);
    completion.doBasicCompletionTest("resource 'res_a' 'b' {x='y'} foo='${concat(res_a.\"b\".<caret>)}'", 0);
  }
  //</editor-fold>


  //<editor-fold desc="Data source completion">
  @Test
  public void testDataSourceTypeCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {} foo='${data.<caret>}'", "data_a");
    completion.doBasicCompletionTest("data 'data_a' 'b' {} foo='${concat(data.<caret>)}'", "data_a");
  }

  @Test
  public void testDataSourceNameCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {} foo='${data.data_a.<caret>}'", 1, "b");
  }

  @Test
  public void testDataSourceNameCompletionConcat() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {} foo='${concat(data.data_a.<caret>)}'", 1, "b");
  }

  @Test
  public void testDataSourceNameCompletionResource() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {}\nresource 'res_a' 'a' {}\nfoo='${data.data_a.<caret>}'", 1, "b");
  }

  @Test
  public void testDataSourcePropertyCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${data.data_a.b.<caret>}'", "count", "x");
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${concat(data.data_a.b.<caret>)}'", "count", "x");
  }

  @Test
  public void testDataSourcePropertyCompletionAfterNumber() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${data.data_a.b.1.<caret>}'", "count", "x");
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${concat(data.data_a.b.1.<caret>)}'", "count", "x");
  }

  @Test
  public void testDataSourcePropertyCompletionAfterSelect() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${data.data_a.b[1].<caret>}'", "count", "x");
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${concat(data.data_a.b[1].<caret>)}'", "count", "x");
  }

  @Test
  public void testDataSourcePropertyCompletionAfterStar() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${data.data_a.b.*.<caret>}'", "count", "x");
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${concat(data.data_a.b.*.<caret>)}'", "count", "x");
  }

  @Test
  public void testDataSourcePropertyCompletionAfterQuotedStar() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${data.data_a.b.\"*\".<caret>}'", "count", "x");
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${concat(data.data_a.b.\"*\".<caret>)}'", "count", "x");
  }

  @Test
  public void testDataSourcePropertyCompletionQuotedDataSourceName() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${data.data_a.\"b\".<caret>}'", 0);
    completion.doBasicCompletionTest("data 'data_a' 'b' {x='y'} foo='${concat(data.data_a.\"b\".<caret>)}'", 0);
  }
  //</editor-fold>

  @Test
  public void testSpecial_HasDynamicAttributes_Property_Not_Advised() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("""
                            data "terraform_remote_state" "x" {}
                            output "a" {
                              value = "${data.terraform_remote_state.x.<caret>}"
                            }""", strings -> {
      then(strings).contains("backend").doesNotContain("__has_dynamic_attributes");
      return true;
    });
  }

  @Test
  public void testLocalCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("foo='${<caret>}'", "local");
  }

  @Test
  public void testLocalCompletionAfter() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("foo='${local.<caret>}'", 0);
  }

  @Test
  public void testLocalsCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("locals {x='y'} foo='${local.<caret>}'", "x");
  }

  @Test
  public void testLocals2Completion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("locals {x='y' a=true} foo='${local.<caret>}'", "x", "a");
  }

  @Test
  public void testDefinedComputedBlockCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("""
                            resource "azurerm_linux_virtual_machine" "example" {
                              name                = "example-machine"
                              resource_group_name = "test-rg"
                              location            = "US West"
                              size                = "Standard_F2"
                              admin_username      = "adminuser"
                              network_interface_ids = [
                                "example-nic"
                              ]
                            
                              admin_ssh_key {
                                username   = "adminuser"
                                public_key = file("~/.ssh/id_rsa.pub")
                              }
                            
                              os_disk {
                                caching              = "ReadWrite"
                                storage_account_type = "Standard_LRS"
                              }
                            
                              source_image_reference {
                                publisher = "Canonical"
                                offer     = "0001-com-ubuntu-server-jammy"
                                sku       = "22_04-lts"
                                version   = "latest"
                              }
                            }
                            
                            output "x" {
                              value = "${azurerm_linux_virtual_machine.example.os_disk.<caret>}"
                            }""", "caching", "storage_account_type");
  }

  @Test
  public void testDefinedFunctionsCompletion() {
    HclCompletionFixture completion = completionFixture.get();
    completion.doBasicCompletionTest("test = '${aws<caret>}'",
                          "provider::aws::arn_build", "provider::aws::arn_parse", "provider::aws::trim_iam_role_path",
                          "provider::timeconv::aws_at", "provider::timeconv::aws_cron");
  }
}
