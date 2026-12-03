// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.runtime

import com.intellij.execution.RunManager
import com.intellij.execution.impl.RunManagerImpl
import com.intellij.openapi.util.JDOMUtil
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.install.TfToolType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.fail
import java.nio.file.Paths

@TestApplication
internal class TfRunConfigurationTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by tfRunConfigurationFixture(projectFixture)

  @Test
  fun testMigratingRunConfigFrom242() {
    val runManager = RunManager.getInstance(myFixture.project) as? RunManagerImpl
    if (runManager == null) {
      fail("Could not get instance of RunManagerImpl")
      return
    }

    val oldStateElement = JDOMUtil.load(Paths.get("$tfRuntimeTestDataPath/run-config-242.xml"))
    runManager.loadState(oldStateElement)

    val tfConfig = runManager.allSettings.firstOrNull()?.configuration as? TfRunConfiguration
    assertNotNull(tfConfig)
    assertEquals("Plan directory 309488", tfConfig?.name)
    assertEquals("Terraform plan", tfConfig?.factory?.id)

    val configurationType = tfConfig?.type as? TfConfigurationType
    assertNotNull(configurationType)
    assertEquals(TfConfigurationType.TF_RUN_CONFIGURATION_ID, configurationType?.id)
  }

  @Test
  fun testGlobalOptionsEditor() {
    val toolType = TfToolType.TERRAFORM
    val configurationType = tfRunConfigurationType(toolType) ?: return
    val initFactory = configurationType.initFactory

    val runManager = RunManager.getInstance(myFixture.project)
    val settings = runManager.createConfiguration("Test 'global option'", initFactory)

    val configuration = settings.configuration as? TfRunConfiguration
    assertNotNull(configuration)
    assertThat(configuration?.globalOptions).isEmpty()
    assertEquals("init", configuration?.programParameters)

    configuration?.globalOptions = " -chdir=/some_dir/some_sub_dir/test.txt   "
    configuration?.programArguments = "   -auto-approve -input=false"
    configuration?.passGlobalOptions = true
    assertEquals("-chdir=/some_dir/some_sub_dir/test.txt init -auto-approve -input=false", configuration?.programParameters)
  }
}