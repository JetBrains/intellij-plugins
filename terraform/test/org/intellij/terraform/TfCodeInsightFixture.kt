// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform

import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.writeAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.modules
import com.intellij.openapi.roots.ModuleRootManager
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.ExactNameTempDirTestFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.fixtures.impl.CodeInsightTestFixtureImpl
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import org.jetbrains.annotations.TestOnly
import java.nio.file.Path

/**
 * Creates a [CodeInsightTestFixture] on the module of [projectFixture] that keeps the exact file names.
 *
 * [projectFixture] must come from `sharedCodeInsightProjectFixture()`.
 * The Terraform file types depend on the full file name, for example `terragrunt.hcl` or `main.tftest.hcl`.
 * The stock `sharedCodeInsightFixture` adds a unique suffix to each name, and each `configureByText` call then adds one more file.
 * This fixture writes the file with the given name, so that a second `configureByText` call replaces the file.
 * After the test, the fixture deletes the files of the test through the VFS.
 */
@TestOnly
fun tfCodeInsightFixture(projectFixture: TestFixture<Project>): TestFixture<CodeInsightTestFixture> =
  testFixture("tfCodeInsightFixture") {
    val moduleRoot = moduleRootFixture(projectFixture)
    val root = moduleRoot.init()
    val fixture = codeInsightFixture(projectFixture, moduleRoot) { ideaProjectFixture, _ ->
      object : CodeInsightTestFixtureImpl(ideaProjectFixture, ExactNameTempDirTestFixture(root)) {
        override fun shouldTrackVirtualFilePointers(): Boolean = false
      }
    }.init()
    initialized(fixture) {}
  }

private fun moduleRootFixture(projectFixture: TestFixture<Project>): TestFixture<Path> = testFixture("tfModuleRootFixture") {
  val project = projectFixture.init()
  val root = readAction { ModuleRootManager.getInstance(project.modules.single()).contentRoots.single() }.toNioPath()
  initialized(root) {
    val directory = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(root) ?: return@initialized
    directory.refresh(false, true)
    writeAction {
      for (child in directory.children) {
        child.delete(this)
      }
    }
  }
}
