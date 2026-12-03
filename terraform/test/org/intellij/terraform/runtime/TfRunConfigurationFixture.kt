// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.runtime

import com.intellij.execution.RunManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.intellij.terraform.TfTestUtils
import org.intellij.terraform.install.TfToolType
import org.jetbrains.annotations.TestOnly

/**
 * The directory of the test data of the run configuration tests.
 */
internal val tfRuntimeTestDataPath: String
  get() = TfTestUtils.getTestDataPath() + "/runtime"

/**
 * Creates a [CodeInsightTestFixture] on the module of [projectFixture] for the run configuration tests.
 * [projectFixture] must come from `sharedCodeInsightProjectFixture()`.
 * The test data path is [tfRuntimeTestDataPath], and the tool path of the project is the Terraform binary name.
 * After the test, the fixture removes the run configurations of the project.
 */
@TestOnly
internal fun tfRunConfigurationFixture(projectFixture: TestFixture<Project>): TestFixture<CodeInsightTestFixture> =
  testFixture("tfRunConfigurationFixture") {
    val fixture = sharedCodeInsightFixture(projectFixture).init()
    fixture.testDataPath = tfRuntimeTestDataPath
    TfProjectSettings.getInstance(fixture.project).toolPath = TfToolType.TERRAFORM.getBinaryName()
    initialized(fixture) {
      withContext(Dispatchers.EDT) {
        val runManager = RunManager.getInstance(fixture.project)
        runManager.allSettings.forEach { runManager.removeConfiguration(it) }
      }
    }
  }
