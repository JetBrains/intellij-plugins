// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.prettierjs

import com.intellij.javascript.nodejs.util.NodePackage
import com.intellij.lang.javascript.workspace.JSTestWorkspace
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.project.Project
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.disposableFixture
import com.intellij.testFramework.junit5.fixture.tempPathFixture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * The members `a` and `b` of one workspace. Member A caches one Prettier service with a fake package, so no test starts Node.js.
 */
@TestApplication
class PrettierWorkspaceMemberTest {
  private val tempFixture = tempPathFixture()
  private val disposable by disposableFixture()

  private lateinit var workspace: JSTestWorkspace
  private val memberA: Project get() = workspace.member("a")
  private val memberB: Project get() = workspace.member("b")

  @BeforeEach
  fun openWorkspace(): Unit = timeoutRunBlocking {
    workspace = JSTestWorkspace.open(tempFixture.get().resolve("work"), listOf("a", "b"), disposable)
  }

  @AfterEach
  fun closeWorkspace() {
    if (!::workspace.isInitialized) return
    PrettierLanguageServiceManager.getInstance(memberA).terminateServices()
    workspace.close()
  }

  @Test
  fun `a config change in member B keeps the service of member A`(): Unit = timeoutRunBlocking {
    val service = cacheService(memberA)

    edtWriteAction { workspace.root(memberB).createChildData(this, ".prettierrc") }
    assertTrue(isCached(memberA, service))

    edtWriteAction { workspace.root(memberA).createChildData(this, ".prettierrc") }
    assertFalse(isCached(memberA, service))
  }

  @Test
  fun `a config change in a parent directory terminates the service of member A`(): Unit = timeoutRunBlocking {
    val service = cacheService(memberA)

    edtWriteAction { checkNotNull(workspace.root(memberA).parent).createChildData(this, ".prettierrc") }

    assertFalse(isCached(memberA, service))
  }

  private suspend fun cacheService(project: Project): PrettierLanguageService {
    val contextFile = edtWriteAction { workspace.root(project).createChildData(this, "index.js") }
    withContext(Dispatchers.EDT) { PlatformTestUtil.dispatchAllEventsInIdeEventQueue() }
    val service = PrettierLanguageService.getInstance(project, contextFile, FAKE_PACKAGE)
    assertTrue(isCached(project, service))
    return service
  }

  private fun isCached(project: Project, service: PrettierLanguageService): Boolean {
    return PrettierLanguageServiceManager.getInstance(project).jsLinterServices.values.any { it.service === service }
  }
}

private val FAKE_PACKAGE = NodePackage("/fake/node_modules/prettier")
