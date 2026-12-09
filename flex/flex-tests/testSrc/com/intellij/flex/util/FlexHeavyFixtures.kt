// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
@file:JvmName("FlexHeavyFixtures")

package com.intellij.flex.util

import com.intellij.ide.highlighter.ModuleFileType
import com.intellij.lang.javascript.flex.FlexModuleType
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.module.Module
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.io.FileUtil
import com.intellij.project.stateStore
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.projectFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import org.jetbrains.annotations.TestOnly

/**
 * Creates the opened project of [JSDaemonAnalyzerTestCaseBase].
 * Declare it as a static field and pass it to the constructor of the base, so that the tests of a class share the project.
 * Create it in the constructor call when each test needs a new project.
 */
@TestOnly
fun flexHeavyProjectFixture(): TestFixture<Project> = projectFixture(openAfterCreation = true)

/**
 * Creates the main Flex module of a test in the project of [projectFixture].
 * The module file is in the project directory, and the module has the name of the test method.
 */
@TestOnly
fun flexHeavyModuleFixture(projectFixture: TestFixture<Project>): TestFixture<Module> = testFixture("flexHeavyModuleFixture") { context ->
  val project = projectFixture.init()
  val name = FileUtil.sanitizeFileName(context.extensionContext.requiredTestMethod.name, false)
  val moduleFile = project.stateStore.projectBasePath.resolve(name + ModuleFileType.DOT_DEFAULT_EXTENSION)
  val manager = ModuleManager.getInstance(project)
  val module = edtWriteAction {
    manager.newModule(moduleFile, FlexModuleType.MODULE_TYPE_ID)
  }
  IndexingTestUtil.suspendUntilIndexesAreReady(project)
  initialized(module) {
    edtWriteAction {
      if (!module.isDisposed) {
        manager.disposeModule(module)
      }
    }
  }
}
