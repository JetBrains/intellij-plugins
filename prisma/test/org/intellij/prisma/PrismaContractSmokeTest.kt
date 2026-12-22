// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.lang.folding.LanguageFolding
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiFile
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.completion.PrismaCompletionFixture
import org.intellij.prisma.completion.prismaCompletionFixture
import org.intellij.prisma.completion.strings
import org.intellij.prisma.ide.structureview.PrismaStructureViewElement
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.PrismaLanguage
import org.intellij.prisma.lang.psi.PrismaBlock
import org.intellij.prisma.lang.psi.PrismaEnumValueDeclaration
import org.intellij.prisma.lang.psi.PrismaFieldDeclaration
import org.intellij.prisma.lang.psi.PrismaModelDeclaration
import org.intellij.prisma.lang.psi.PrismaNamedElement
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.time.Duration.Companion.minutes

/**
 * Each native feature works on real contracts and gives no Prisma 7 result there:
 * highlighting, folding, the structure view, find usages, rename, reformat, and completion.
 * The contracts are the prisma/orm examples and the reference contracts of the parser tests.
 */
@TestApplication
class PrismaContractSmokeTest {
  private val prisma: PrismaCompletionFixture by prismaCompletionFixture("")

  @Test
  fun testPrisma8Demo() = doTest("contractExamples/prisma8Demo.prisma")

  @Test
  fun testSupabase() = doTest("contractExamples/supabase.prisma")

  @Test
  fun testPostgisDemo() = doTest("contractExamples/postgisDemo.prisma")

  @Test
  fun testMongoDemo() = doTest("contractExamples/mongoDemo.prisma")

  @Test
  fun testMultiExtension() = doTest("contractExamples/multiExtension.prisma")

  @Test
  fun testPrismaNextMigration() = doTest("contractExamples/prismaNextMigration.prisma")

  @Test
  fun testNativeEnums() = doTest("contractExamples/nativeEnums.prisma")

  @Test
  fun testContractExtensions() = doTest("contractExamples/contractExtensions.prisma")

  @Test
  fun testBetterAuth() = doTest("contractExamples/betterAuth.prisma")

  @Test
  fun testReferencePostgres() = doTest("parser/contractReferencePostgres.prisma")

  @Test
  fun testReferenceMongo() = doTest("parser/contractReferenceMongo.prisma")

  @Test
  fun testReferenceDates() = doTest("parser/contractReferenceDates.prisma")

  private fun doTest(path: String): Unit = timeoutRunBlocking(5.minutes) {
    val text = File(getPrismaTestDataPath(), path).readText()

    val attributePositions = withContext(Dispatchers.EDT) {
      val file = prisma.fixture.configureByText(PrismaFileType, text)
      assertThat(prisma.fixture.doHighlighting(HighlightSeverity.ERROR).map(HighlightInfo::getDescription)).isEmpty()

      val folding = LanguageFolding.INSTANCE.forLanguage(PrismaLanguage)
      assertThat(LanguageFolding.buildFoldingDescriptors(folding, file, prisma.fixture.editor.document, false)).isNotEmpty()

      assertThat(structureTexts(PrismaStructureViewElement(file))).allMatch { !it.isNullOrBlank() && it != "null" }

      val named = PsiTreeUtil.findChildrenOfType(file, PrismaNamedElement::class.java)
      for (element in named.take(30)) {
        prisma.fixture.findUsages(element)
      }

      val positions = attributePositions(file)

      PsiTreeUtil.findChildOfType(file, PrismaModelDeclaration::class.java)?.let { model ->
        prisma.fixture.renameElement(model, "${model.name}Renamed")
        assertThat(PsiTreeUtil.hasErrorElements(file)).describedAs("errors after rename").isFalse()
      }

      val once = reformat(file)
      assertThat(reformat(file)).describedAs("a second reformat changes the text").isEqualTo(once)
      assertThat(PsiTreeUtil.hasErrorElements(file)).describedAs("errors after reformat").isFalse()
      positions
    }

    for (offset in attributePositions) {
      val lookups = prisma.getLookupElements(text.substring(0, offset) + " <caret>" + text.substring(offset)).strings
      assertThat(lookups).describedAs("attributes at %s", offset).isNotEmpty().noneMatch { it.startsWith("@db") }
    }

    val keywords = prisma.getLookupElements("$text\n<caret>\n").strings
    assertThat(keywords).contains("model").doesNotContain("datasource", "generator")
  }

  /**
   * The end offsets of the first two fields or enum values of each block, where attribute completion runs.
   */
  private suspend fun attributePositions(file: PsiFile): List<Int> = readAction {
    PsiTreeUtil.findChildrenOfType(file, PrismaBlock::class.java).flatMap { block ->
      block.children.filter { it is PrismaFieldDeclaration || it is PrismaEnumValueDeclaration }.take(2).map { it.textRange.endOffset }
    }
  }

  private fun reformat(file: PsiFile): String {
    WriteCommandAction.runWriteCommandAction(file.project) { CodeStyleManager.getInstance(file.project).reformat(file) }
    return file.text
  }

  private fun structureTexts(element: StructureViewTreeElement): List<String?> =
    listOf(element.presentation.presentableText) +
    element.children.flatMap { structureTexts(it as StructureViewTreeElement) }
}
