// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.cli

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import one.util.streamex.StreamEx
import org.angular2.Angular2TestUtil
import org.angular2.cli.config.AngularConfig
import org.angular2.cli.config.AngularConfigProvider.Companion.findAngularConfig
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource
import java.io.File
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

@TestApplication
@ParameterizedClass(name = "{0}")
@MethodSource("testNames")
class Angular2ConfigTest(private val myDirName: String) {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = Angular2TestUtil.getBaseTestDataPath() + "cli/config"
  }

  @Test
  fun testParsing(): Unit = timeoutRunBlocking {
    val vFile = myFixture.copyDirectoryToProject(myDirName, "./")
    val config = ReadAction.compute<AngularConfig?, RuntimeException> { findAngularConfig(myFixture.project, vFile) }!!
    myFixture.configureByText("out.txt", lightPaths(config.toString(), vFile) + "\n")
    myFixture.checkResultByFile(myDirName + "/" + config.file.getName() + ".parsed",
                                true)
  }

  @Test
  fun testTsLintConfigSelection(): Unit = timeoutRunBlocking {
    val rootDir = myFixture.copyDirectoryToProject(myDirName, "./")
    val config = ReadAction.compute<AngularConfig, RuntimeException> { findAngularConfig(myFixture.project, rootDir) }
    assertNotNull(config)
    val tslintTest = rootDir.findFileByRelativePath("tslint-test.json") ?: error("no tslint-test.json")
    var tests: JsonObject
    tslintTest.getInputStream().use { `in` -> tests = JsonParser().parse(InputStreamReader(`in`, StandardCharsets.UTF_8)) as JsonObject }
    for (entry in tests.entrySet()) {
      val file = myFixture.findFileInTempDir(entry.key!!) ?: error(entry.key!!)
      val value = readAction {
        config.getProject(file)
          ?.getTsLintConfigurations(myFixture.project)
          ?.firstNotNullOfOrNull { it.getTsLintConfig(file) }
          ?.path
      }
      if (value != null) {
        entry.setValue(JsonPrimitive(lightPaths(value, rootDir)))
      }
      else {
        entry.setValue(null)
      }
    }
    myFixture.configureByText("out.txt",
                              GsonBuilder().setPrettyPrinting()
                                .serializeNulls()
                                .create()
                                .toJson(tests) + "\n")
    myFixture.checkResultByFile("$myDirName/tslint-test.json",
                                true)
  }

  /**
   * Replaces the temp directory [root] in [text] with the root of the light test file system, `temp:///src`, that the test data holds.
   */
  private fun lightPaths(text: String, root: VirtualFile): String =
    text.replace(root.url, "temp:///src").replace(root.path, "/src")

  companion object {
    @JvmStatic
    fun testNames(): List<String> {
      val testData = File(Angular2TestUtil.getBaseTestDataPath() + "cli/config")
      return StreamEx.of(*testData.listFiles())
        .filter { file: File -> file.isDirectory() }
        .map { file: File -> file.getName() }
        .toList()
    }
  }
}
