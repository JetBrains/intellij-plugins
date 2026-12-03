// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config;

import com.intellij.openapi.util.text.StringUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.util.containers.ContainerUtil;
import org.intellij.terraform.config.model.BlockType;
import org.intellij.terraform.config.model.DataSourceType;
import org.intellij.terraform.config.model.HclType;
import org.intellij.terraform.config.model.PropertyOrBlockType;
import org.intellij.terraform.config.model.PropertyType;
import org.intellij.terraform.config.model.ProviderType;
import org.intellij.terraform.config.model.ProvisionerType;
import org.intellij.terraform.config.model.ResourceType;
import org.intellij.terraform.config.model.TfFunction;
import org.intellij.terraform.config.model.TfTypeModel;
import org.intellij.terraform.config.model.TypeModelProvider;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class TfModelProviderTest {
  @Test
  public void testModelIsLoaded() {
    //noinspection unused
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
  }

  @Test
  public void testProperlyParsedOsDiskConfig() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);
    final ResourceType azurerm_linux_virtual_machine = model.getResourceType("azurerm_linux_virtual_machine", null);
    assertNotNull(azurerm_linux_virtual_machine);
    final Map<String, PropertyOrBlockType> properties = azurerm_linux_virtual_machine.getProperties();
    final PropertyOrBlockType os_disk = properties.get("os_disk");
    assertNotNull(os_disk);
    final BlockType os_disk_block = (BlockType)os_disk;
    assertNotNull(os_disk_block);
    Map<String, PropertyOrBlockType> properties3 = os_disk_block.getProperties();
    final PropertyOrBlockType diff_disk_settings = properties3.get("diff_disk_settings");
    assertNotNull(diff_disk_settings);
    final BlockType diff_disk_settings_block = (BlockType)diff_disk_settings;
    assertNotNull(diff_disk_settings_block);
    Map<String, PropertyOrBlockType> properties2 = diff_disk_settings_block.getProperties();
    assertNotNull(properties2.get("option"));
    assertNotNull(properties2.get("placement"));
  }

  // Test for #67
  @Test
  public void test_azurerm_kubernetes_cluster_values() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);

    final ResourceType azurerm_kubernetes_cluster = model.getResourceType("azurerm_kubernetes_cluster", null);
    assertNotNull(azurerm_kubernetes_cluster);
    final Map<String, PropertyOrBlockType> properties = azurerm_kubernetes_cluster.getProperties();

    final PropertyOrBlockType default_node_pool = properties.get("default_node_pool");
    assertNotNull(default_node_pool);
    final BlockType default_node_pool_block = (BlockType)default_node_pool;
    assertNotNull(default_node_pool_block);

    Map<String, PropertyOrBlockType> properties3 = default_node_pool_block.getProperties();
    final PropertyOrBlockType linux_os_config = properties3.get("linux_os_config");
    assertNotNull(linux_os_config);
    final BlockType linux_os_config_block = (BlockType)linux_os_config;
    assertNotNull(linux_os_config_block);

    Map<String, PropertyOrBlockType> properties2 = linux_os_config_block.getProperties();
    PropertyOrBlockType sysctl_config = properties2.get("sysctl_config");
    assertTrue(sysctl_config instanceof BlockType);
    assertNotNull(sysctl_config);
    assertFalse(sysctl_config.getRequired());

    Map<String, PropertyOrBlockType> properties1 = ((BlockType)sysctl_config).getProperties();
    PropertyOrBlockType kernel_threads_max = properties1.get("kernel_threads_max");
    assertNotNull(kernel_threads_max);
  }

  @Test
  public void test_azurerm_storage_encryption_scope_depends_on() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);

    final DataSourceType azurerm_storage_encryption_scope = model.getDataSourceType("azurerm_storage_encryption_scope", null);
    assertNotNull(azurerm_storage_encryption_scope);
    final Map<String, PropertyOrBlockType> properties = azurerm_storage_encryption_scope.getProperties();

    final PropertyOrBlockType depends_on = properties.get("depends_on");
    assertNotNull(depends_on);
    assertInstanceOf(PropertyType.class, depends_on);

    PropertyType contextProperty = (PropertyType)depends_on;
    HclType type = contextProperty.getType();
    assertEquals("list", type.getPresentableText().toLowerCase(Locale.ROOT));
  }

  // Have explicit mode == attr, yet it's a block
  @Test
  public void test_azurerm_application_security_group_provisioner() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);

    final ResourceType azurerm_application_security_group = model.getResourceType("azurerm_application_security_group", null);
    assertNotNull(azurerm_application_security_group);
    final Map<String, PropertyOrBlockType> properties = azurerm_application_security_group.getProperties();

    final PropertyOrBlockType provisioner = properties.get("provisioner");
    assertNotNull(provisioner);
    assertInstanceOf(BlockType.class, provisioner);
  }

  @Test
  public void test_containers_as_block_type_if_non_scalar_typed() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);

    assertInstanceOf(PropertyType.class, model.getResourceType("vault_audit", null).getProperties().get("path"));
    PropertyOrBlockType accessPolicyBlockType = model.getResourceType("azurerm_key_vault", null).getProperties().get("access_policy");
    assertInstanceOf(BlockType.class, accessPolicyBlockType);
    assertThat(((BlockType)accessPolicyBlockType).getProperties().keySet()).contains("application_id", "certificate_permissions", "key_permissions", "object_id", "secret_permissions", "storage_permissions", "tenant_id");

  }

  // Have dynamic attributes
  @Test
  public void test_external_result() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);

    final DataSourceType external = model.getDataSourceType("external", null);
    assertNotNull(external);
    final Map<String, PropertyOrBlockType> properties = external.getProperties();

    final PropertyOrBlockType result = properties.get("result");
    assertNotNull(result);

    assertInstanceOf(PropertyType.class, result);
    PropertyType resultAsProperty = (PropertyType)result;
    HclType type = resultAsProperty.getType();
    assertEquals("map(string)", type.getPresentableText().toLowerCase(Locale.ROOT));
  }

  @Test
  public void test_kubernetes_provider_exec() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);
    ProviderType k8s = model.getProviderType("kubernetes", null);
    assertNotNull(k8s);
    PropertyOrBlockType pobt = k8s.getProperties().get("exec");
    assertNotNull(pobt);
    assertInstanceOf(BlockType.class, pobt);
    BlockType prop = (BlockType)pobt;
    assertEquals("exec({api_version=string, args=list(string), command=string, env=map(string)})",
                 prop.getPresentableText().toLowerCase(Locale.ROOT));
  }

  @Test
  public void testAllResourcesForSameProviderHasSamePrefix() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);
    Set<String> exceptions = Set.of("catchpoint/catchpoint", "paloaltonetworks/scm", "rubrikinc/rubrik", "sap-cloud-infrastructure/sci");
    model.allProviders().iterator().forEachRemaining(provider -> {
      String providerFullName = provider.getFullName().toLowerCase(Locale.getDefault());
      final Set<String> names = new HashSet<>();
      List<ResourceType> resourceTypes = model.getResourcesByProvider().get(providerFullName);
      if (resourceTypes != null) {
        resourceTypes.iterator().forEachRemaining(resource -> {
          String typePrefix = StringUtil.substringBefore(resource.getType(), "_");
          if (typePrefix != null) {
            names.add(typePrefix);
          }
        });
      }
      if (!names.isEmpty() && !exceptions.contains(providerFullName)) {
        assertSame(1, names.size(), "%s does not have the same prefix for its resources".formatted(providerFullName));
      }
    });
  }

  @Test
  public void testAllDataSourcesForSameProviderHasSamePrefix() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);
    Set<String> exceptions = Set.of("cloudposse/awsutils", "paloaltonetworks/scm", "rubrikinc/rubrik", "sap-cloud-infrastructure/sci");
    model.allProviders().iterator().forEachRemaining(provider -> {
      String providerFullName = provider.getFullName().toLowerCase(Locale.getDefault());
      final Set<String> names = new HashSet<>();
      List<DataSourceType> datasourceTypes = model.getDataSourcesByProvider().get(providerFullName);
      if (datasourceTypes != null) {
        datasourceTypes.iterator().forEachRemaining(resource -> {
          String typePrefix = StringUtil.substringBefore(resource.getType(), "_");
          if (typePrefix != null) {
            names.add(typePrefix.toLowerCase(Locale.getDefault()));
          }
        });
      }
      if (!names.isEmpty() && !exceptions.contains(providerFullName)) {
        assertSame(1, names.size(), "%s does not have the same prefix for its datasources".formatted(providerFullName));
      }
    });
  }


  @Test
  public void testResourceWithSimilarNameInDifferentProviders() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);

    List<String> resources = new ArrayList<>();
    model.allResources().iterator().forEachRemaining(it -> {
      if (it.getType().equals("google_sql_database")) {
        resources.add(it.getType()+": "+it.getProvider().getFullName());
      }
    });

    List<String> datasources = new ArrayList<>();
    model.allDataSources().iterator().forEachRemaining(it -> {
      if (it.getType().equals("google_compute_instance")) {
        datasources.add(it.getType()+": "+it.getProvider().getFullName());
      }
    });
    assertThat(resources).contains("google_sql_database: DrFaust92/google", "google_sql_database: hashicorp/google-beta", "google_sql_database: hashicorp/google");
    assertThat(datasources).contains("google_compute_instance: DrFaust92/google", "google_compute_instance: hashicorp/google-beta", "google_compute_instance: hashicorp/google");
  }

  @Test
  public void testProvisionersLoaded() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    List<String> provisionerTypes = ContainerUtil.map(model.getProvisioners(), ProvisionerType::getType);
    assertEquals(List.of("file", "local-exec", "remote-exec"), provisionerTypes);
  }

  @Test
  public void testBuiltinFunctionsLoaded() {
    final TfTypeModel model = TypeModelProvider.Companion.getGlobalModel();
    assertNotNull(model);

    TfFunction abs = model.getFunction("abs");
    assertNotNull(abs);
    assertEquals("number", abs.getReturnType().getPresentableText());
    assertEquals("(num: number)", abs.getArgumentsAsText());
    assertNotNull(abs.getDescription());

    TfFunction coalesce = model.getFunction("coalesce");
    assertNotNull(coalesce);
    assertThat(coalesce.getArguments()).isEmpty();
    assertNotNull(coalesce.getVariadic());

    assertNotNull(model.getFunction("templatestring"));
    assertNull(model.getFunction("core::abs"));
  }

}