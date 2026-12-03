// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.lang.expr

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.impl.DebugUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.angular2.Angular2TestUtil
import org.angular2.lang.html.Angular2TemplateSyntax
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.File

@TestApplication
open class Angular2ParserTest {

  protected open val templateSyntax: Angular2TemplateSyntax get() = Angular2TemplateSyntax.V_2

  private val project get() = projectFixture.get()

  @ParameterizedTest(name = "{0}")
  @MethodSource("fileSuffixes")
  fun runSingle(fileSuffix: String) {
    doSingleTest(fileSuffix, TEST_DATA_PATH)
  }

  private fun doSingleTest(suffix: String, path: String) {
    val text = FileUtil.loadFile(File(path, suffix), true)
    val result = StringBuilder()
    val firstDot = suffix.indexOf('.')
    val extension = suffix.substring(0, firstDot)
    val secondDot = suffix.indexOf('.', firstDot + 1)
    val name = if (secondDot > 0) suffix.substring(firstDot + 1, secondDot) else ""
    for (line in StringUtil.splitByLines(text)) {
      if (!result.isEmpty()) result.append("------\n")
      result.append(runReadActionBlocking {
        val psiFile = PsiFileFactory.getInstance(project)
          .createFileFromText("test.$name.$extension", templateSyntax.expressionLanguage, line)
        DebugUtil.psiToString(psiFile, true, false)
      })
    }
    PlatformTestUtil.assertSameLinesWithFile(findTestDataFile(path, suffix.replace("js", "txt")),
                            result.toString())
  }

  private fun findTestDataFile(basePath: String, fileName: String): String {
    // Iterate over syntax versions starting from the `templateSyntax` down to V_2
    return Angular2TemplateSyntax.entries.toList().asReversed().asSequence()
             .dropWhile { it != templateSyntax }
             .filter { it != Angular2TemplateSyntax.V_2_NO_EXPANSION_FORMS }
             .firstNotNullOfOrNull { syntax ->
               "${basePath}${syntax.dirSuffix}/$fileName".takeIf { File(it).exists() }
             }
           ?: "${basePath}${templateSyntax.dirSuffix}/$fileName"
  }

  private val Angular2TemplateSyntax.dirSuffix: String get() = if (this == Angular2TemplateSyntax.V_2) "" else "_$this"

  companion object {
    private val projectFixture = projectFixture()

    private val TEST_DATA_PATH: String = Angular2TestUtil.getBaseTestDataPath() + "expr/parser"

    /**
     * The `.js` files of the test data directory, as `LightPlatformCodeInsightTestCase.params` lists them for JUnit 4.
     */
    @JvmStatic
    fun fileSuffixes(): List<String> =
      File(TEST_DATA_PATH).listFiles()!!.map { it.name }.filter { it.endsWith("js") }
  }
}
