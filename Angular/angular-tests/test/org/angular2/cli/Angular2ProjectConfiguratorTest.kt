// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.cli

import com.intellij.execution.RunManager
import com.intellij.openapi.application.readAction
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.util.Ref
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.common.waitUntil
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@TestApplication
class Angular2ProjectConfiguratorTest {
  private val projectFixture = codeInsightProjectFixture()

  private val myFixture by codeInsightFixture(projectFixture)

  /**
   * The project has no `package.json`, because `PackageJsonExcludeContributor` excludes the same directories next to that file.
   */
  @Test
  fun testExcludes(): Unit = timeoutRunBlocking(context = Dispatchers.Default) {
    val angularJson = addFile("angular.json", ANGULAR_JSON)
    val distFile = addFile("dist/main.js", "")
    val tmpFile = addFile("tmp/main.js", "")
    val sourceFile = addFile("src/main.ts", "")
    assertThat(listOf(distFile, tmpFile, sourceFile).filter { isExcluded(it) }).isEmpty()

    configure(angularJson.parent)

    waitUntil("The dist and tmp directories are not excluded") { isExcluded(distFile) && isExcluded(tmpFile) }
    assertThat(isExcluded(sourceFile)).isFalse()
  }

  @Test
  fun testRunConfigurations(): Unit = timeoutRunBlocking(context = Dispatchers.Default) {
    addFile("package.json", PACKAGE_JSON)
    val angularJson = addFile("angular.json", ANGULAR_JSON)

    configure(angularJson.parent)

    waitUntil("The npm run configuration is not selected") {
      RunManager.getInstance(myFixture.project).selectedConfiguration?.name == "Angular CLI Server"
    }
  }

  @Test
  fun testProjectWithoutAngularCli(): Unit = timeoutRunBlocking(context = Dispatchers.Default) {
    val sourceFile = addFile("main.ts", "")
    val distFile = addFile("dist/main.js", "")

    configure(sourceFile.parent)

    assertThat(isExcluded(distFile)).isFalse()
  }

  private fun addFile(path: String, text: String): VirtualFile = myFixture.addFileToProject(path, text).virtualFile

  private suspend fun configure(baseDir: VirtualFile) {
    Angular2ProjectConfigurator().configure(myFixture.project, baseDir, Ref(), false)
  }

  private suspend fun isExcluded(file: VirtualFile): Boolean = readAction {
    ProjectFileIndex.getInstance(myFixture.project).isExcluded(file)
  }
}

private const val PACKAGE_JSON = """{ "name": "app", "scripts": { "start": "ng serve" } }"""
private const val ANGULAR_JSON = """{ "version": 1, "projects": {} }"""
