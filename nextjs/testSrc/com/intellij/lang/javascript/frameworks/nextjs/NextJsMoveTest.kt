package com.intellij.lang.javascript.frameworks.nextjs

import com.intellij.lang.javascript.JSFixtureOptions
import com.intellij.lang.javascript.JSMoveFixture.jsMoveFixture
import com.intellij.lang.javascript.jsProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test

@TestApplication
class NextJsMoveTest {
  private val projectFixture = jsProjectFixture()
  private val js by jsMoveFixture(projectFixture, JSFixtureOptions(NextJsTestUtil.getTestDataPath()).withBasePath("/move/"))

  @Test
  fun testForm() {
    js.doTest("pages/component.js", "pages/target")
  }

  @Test
  fun testPlaceholder() {
    js.doTest("pages/post", "pages/test")
  }

  @Test
  fun testPagesDynamicFolder() {
    js.doTest("pages/post/[id]", "pages/post/test")
  }

  @Test
  fun testSrcPagesComponentFile() {
    js.doTest("src/components/home.tsx", "src/components/home")
  }

  @Test
  fun testAppRouteGroup() {
    js.doTest("app/dashboard", "app/(dashboard)")
  }

  @Test
  fun testAppPlainFolder() {
    js.doTest("app/dashboard", "app/admin")
  }

  @Test
  fun testAppDynamicParent() {
    js.doTest("app/[locale]/about", "app/[locale]/company")
  }

  @Test
  fun testAppLeafFolder() {
    js.doTest("app/about", "app/company")
  }

  @Test
  fun testAppDynamicFolder() {
    js.doTest("app/users/[id]", "app/members")
  }

  @Test
  fun testAppRouteGroupFolder() {
    js.doTest("app/(shop)", "app/store")
  }
}