// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.navigation

import com.intellij.ide.actions.GotoRelatedSymbolAction
import com.intellij.navigation.ItemPresentation
import com.intellij.navigation.NavigationItem
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.util.text.StringUtil
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.psi.PsiElement
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.presentation.java.SymbolPresentationUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.util.streamex.StreamEx
import org.angular2.Angular2TestUtil
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
@ParameterizedClass(name = "{0}")
@MethodSource("testNames")
class Angular2GotoRelatedTest(private val myTestDir: String) {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = Angular2TestUtil.getBaseTestDataPath() + "navigation/related/" + myTestDir
  }

  @Test
  fun singleTest(): Unit = timeoutRunBlocking {
    myFixture.setCaresAboutInjection(false)
    val root = myFixture.copyDirectoryToProject(".", ".")
    val testFile = myFixture.findFileInTempDir("test.txt")
    val result: MutableList<String> = ArrayList()
    try {
      BufferedReader(InputStreamReader(testFile.getInputStream(), StandardCharsets.UTF_8)).use { reader ->
        var line = ""
        while (reader.readLine()?.also { line = it } != null) {
          if (line.trim { it <= ' ' }.isEmpty() || line.startsWith(" ")) {
            continue
          }
          result.add(line)
          val input = StringUtil.split(line, "#")
          assert(!input.isEmpty())
          myFixture.configureFromTempProjectFile(input[0])
          if (input.size > 1) {
            withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature(input[1].replace("{caret}", "<caret>")) }
          }
          withContext(Dispatchers.EDT) { stringifiedRelatedItems }.mapTo(result) { " " + it.replace(root.path, "/src") }
        }
      }
    }
    catch (e: IOException) {
      throw RuntimeException(e)
    }
    myFixture.configureFromTempProjectFile("test.txt")
    WriteCommandAction.runWriteCommandAction(myFixture.project) { myFixture.getDocument(myFixture.getFile()).setText(StringUtil.join(result, "\n")) }
    myFixture.checkResultByFile("test.txt")
  }

  private val stringifiedRelatedItems: List<String>
    get() = GotoRelatedSymbolAction.getItems(myFixture.getFile(), myFixture.getEditor())
      .asSequence()
      .filter { it.group == "Angular Component" }
      .map { item ->
        val presentation = getPresentation(item.element!!)
        val file = item.element!!.getContainingFile()
        val name = item.customName ?: SymbolPresentationUtil.getSymbolPresentableText(item.element!!)
        val location = if (file != null && name != file.getName()) "(" + file.getName() + ")" else null
        (item.mnemonic.toString() + ". "
         + name + " "
         + (item.customContainerName ?: location) + " <"
         + presentation.getPresentableText() + ", "
         + presentation.locationString?.let { FileUtil.toSystemIndependentName(it) } + ">")
      }
      .toList()

  companion object {
    @JvmStatic
    fun testNames(): List<String> {
      return StreamEx.of(*File(Angular2TestUtil.getBaseTestDataPath(), "navigation/related").listFiles())
        .map { obj: File -> obj.getName() }
        .sorted()
        .toList()
    }

    private fun getPresentation(element: PsiElement): ItemPresentation {
      return if (element is NavigationItem) {
        (element as NavigationItem).getPresentation()!!
      }
      else element as ItemPresentation
    }
  }
}
