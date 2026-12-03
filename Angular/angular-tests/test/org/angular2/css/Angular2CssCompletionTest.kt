// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.css

import com.intellij.openapi.application.EDT
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TestUtil
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2CssCompletionTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "css/completion"
  }

  @Test
  fun testLocalCssCompletionHtml(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("local-stylesheet-ext.html", "local-stylesheet-ext.ts", "local-stylesheet-ext.css", "package.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("class=\"<caret>\"") }
    myFixture.completeBasic()
    assertEquals(mutableListOf("", "local-class-ext", "local-class-int"), ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
    myFixture.type('\n')
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("id=\"<caret>\"") }
    myFixture.completeBasic()
    assertEquals(mutableListOf("local-id-ext", "local-id-int"), ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
  }

  @Test
  fun testLocalCssCompletionLocalCss(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("local-stylesheet-ext.ts", "local-stylesheet-ext.css", "local-stylesheet-ext.html", "package.json")
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature(".<caret> {") }
    myFixture.completeBasic()
    assertEquals(mutableListOf("class-in-html", "local-class-ext"), ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
    myFixture.type('\n')
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("#<caret> {") }
    myFixture.completeBasic()
    assertEquals(mutableListOf("id-in-html", "local-id-ext"), ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
  }

  @Test
  fun testPreprocessorIncludePaths(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("angular.json",
                               "{\"projects\":{\"foo\":{\"root\":\"src\",\"architect\":{\"build\":{\"builder\":\"z\"," +
                               "\"options\":{\"stylePreprocessorOptions\":{\"includePaths\":[\"src/foo\"]}}}}}}}")
    myFixture.addFileToProject("src/_var1.scss", "")
    myFixture.addFileToProject("src/foo/_var2.scss", "")
    myFixture.addFileToProject("src/foo/bar/_var3.scss", "")
    myFixture.addFileToProject("src/foobar/main.scss", "@import '<caret>';")
    myFixture.configureFromTempProjectFile("src/foobar/main.scss")
    myFixture.completeBasic()

    //todo remove src context
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("var1", "foobar", "foo", // TODO - present only if Angular framework detected
                                      "~foo", "~foobar", "bar", "var2", "src")
  }

  @Test
  fun testBaseURLPriority(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("tsconfig.json", "{\"compilerOptions\": {\"baseUrl\": \"./src/foo\"}}")
    myFixture.addFileToProject("angular.json",
                               "{\"projects\":{\"foo\":{\"root\":\"src\",\"architect\":{\"build\":{\"builder\":\"z\"," +
                               "\"options\":{\"tsConfig\":\"tsconfig.json\",\"stylePreprocessorOptions\":{\"includePaths\":[\"src/foo\"]}}}}}}}")
    myFixture.addFileToProject("src/_var1.scss", "")
    myFixture.addFileToProject("src/foo/_var2.scss", "")
    myFixture.addFileToProject("src/foo/bar/_var3.scss", "")
    myFixture.addFileToProject("src/foobar/main.scss", "@import '<caret>';")
    myFixture.configureFromTempProjectFile("src/foobar/main.scss")
    myFixture.completeBasic()

    //todo remove src context
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("var1", "foobar", "foo", // TODO - present only if Angular framework detected
                                      "~bar", "bar", "var2", "src")
  }

  @Test
  fun testLegacyPreprocessorIncludePaths(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject(".angular-cli.json",
                               "{ \"apps\": [{\"root\": \"src\", \"stylePreprocessorOptions\": {\"includePaths\": [\"foo\"]}}]}")
    myFixture.addFileToProject("src/_var1.scss", "")
    myFixture.addFileToProject("src/foo/_var2.scss", "")
    myFixture.addFileToProject("src/foo/bar/_var3.scss", "")
    myFixture.configureByText("main.scss", "@import '<caret>';")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).containsOnly("var1", "foo", // TODO - present only if Angular framework detected
                                      "src", "~foo", "bar", "var2")
  }
}
