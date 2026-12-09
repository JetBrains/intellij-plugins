package com.intellij.lang.javascript.frameworks.nextjs

import com.intellij.lang.javascript.JSFixtureOptions
import com.intellij.lang.javascript.JSMultiFileFixture.Companion.jsMultiFileFixture
import com.intellij.lang.javascript.jsProjectFixture
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test

@TestApplication
class NextJsRenameTest {
  private val projectFixture = jsProjectFixture()
  private val js by jsMultiFileFixture(projectFixture, JSFixtureOptions(NextJsTestUtil.getTestDataPath()).withBasePath("/rename/"))

  @Test
  fun testLeafFolder() {
    doTest("app/about", "info")
  }

  @Test
  fun testDynamicFolder() {
    doTest("app/users/[id]", "[userId]")
  }

  @Test
  fun testRouteGroup() {
    doTest("app/(shop)", "(store)")
  }

  private fun doTest(directoryPath: String, newName: String) {
    js.doTest({ rootDir, _ ->
      val directory = checkNotNull(VfsUtilCore.findRelativeFile(directoryPath, rootDir)) { directoryPath }
      js.fixture.renameElement(checkNotNull(js.fixture.psiManager.findDirectory(directory)), newName)
    })
  }
}
