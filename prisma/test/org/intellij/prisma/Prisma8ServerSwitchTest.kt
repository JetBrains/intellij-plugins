// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.codeInsight.highlighting.HighlightUsagesHandler
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.application.EDT
import com.intellij.openapi.util.registry.Registry
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.documentation.PrismaDocumentationProvider
import org.intellij.prisma.ide.lsp.PRISMA_8_LSP_REGISTRY_KEY
import org.intellij.prisma.ide.lsp.Prisma8ServerFeature
import org.intellij.prisma.ide.lsp.Prisma8ServerState
import org.intellij.prisma.lang.psi.PrismaModelDeclaration
import org.intellij.prisma.lang.psi.PrismaReferenceElement
import org.junit.jupiter.api.Test

/**
 * A contract takes a smart feature only from the Prisma 8 language server while that server runs and offers the feature.
 * The tests declare the features of a running server and check that the native source of each one turns off.
 */
@TestApplication
class Prisma8ServerSwitchTest {
  private val prisma: PrismaFixture by prismaFixture("")

  @Test
  fun testNativeReferenceWithoutServer(): Unit = onEdt {
    assertThat(configureReference(CONTRACT_WITH_REFERENCE).reference).isNotNull()
  }

  @Test
  fun testNoNativeReferenceWhileServerSuppliesNavigation(): Unit = onEdt {
    serve(Prisma8ServerFeature.NAVIGATION)
    val element = configureReference(CONTRACT_WITH_REFERENCE)
    assertThat(element.reference).isNull()
    // The native resolve stays for the native features that are still on.
    assertThat(element.resolve()).isInstanceOf(PrismaModelDeclaration::class.java)
  }

  @Test
  fun testNativeReferenceWhileServerSuppliesOnlyCompletion(): Unit = onEdt {
    serve(Prisma8ServerFeature.COMPLETION, Prisma8ServerFeature.HOVER, Prisma8ServerFeature.DIAGNOSTICS)
    assertThat(configureReference(CONTRACT_WITH_REFERENCE).reference).isNotNull()
  }

  @Test
  fun testNativeReferenceInPrisma7File(): Unit = onEdt {
    serve(*Prisma8ServerFeature.entries.toTypedArray())
    assertThat(configureReference(CONTRACT_WITH_REFERENCE.removePrefix("// use prisma-8\n")).reference).isNotNull()
  }

  @Test
  fun testNativeReferenceWhenFlagIsOff(): Unit = onEdt {
    Registry.get(PRISMA_8_LSP_REGISTRY_KEY).setValue(false, prisma.fixture.testRootDisposable)
    serve(Prisma8ServerFeature.NAVIGATION)
    assertThat(configureReference(CONTRACT_WITH_REFERENCE).reference).isNotNull()
  }

  @Test
  fun testDeclarationIsTargetWithoutServer(): Unit = onEdt {
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_DECLARATION)
    assertThat(targetElement()).isInstanceOf(PrismaModelDeclaration::class.java)
  }

  @Test
  fun testDeclarationIsNoTargetWhileServerSuppliesNavigation(): Unit = onEdt {
    serve(Prisma8ServerFeature.NAVIGATION)
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_DECLARATION)
    assertThat(targetElement()).isNull()
  }

  @Test
  fun testNativeCompletionWithoutServer(): Unit = onEdt {
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_COMPLETION)
    prisma.fixture.completeBasic()
    assertThat(prisma.fixture.lookupElementStrings).contains("User")
  }

  @Test
  fun testNoNativeCompletionWhileServerSuppliesCompletion(): Unit = onEdt {
    serve(Prisma8ServerFeature.COMPLETION)
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_COMPLETION)
    prisma.fixture.completeBasic()
    assertThat(prisma.fixture.lookupElementStrings.orEmpty()).isEmpty()
  }

  @Test
  fun testParserErrorWithoutServer(): Unit = onEdt {
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_SYNTAX_ERROR)
    assertThat(errors()).isNotEmpty()
  }

  @Test
  fun testNoParserErrorWhileServerReportsErrors(): Unit = onEdt {
    serve(Prisma8ServerFeature.DIAGNOSTICS)
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_SYNTAX_ERROR)
    assertThat(errors()).isEmpty()
  }

  @Test
  fun testNativeDocumentationWithoutServer(): Unit = onEdt {
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_DECLARATION)
    assertThat(PrismaDocumentationProvider().generateDoc(declarationAtCaret(), null)).isNotNull()
  }

  @Test
  fun testNoNativeDocumentationWhileServerSuppliesHover(): Unit = onEdt {
    serve(Prisma8ServerFeature.HOVER)
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_DECLARATION)
    assertThat(PrismaDocumentationProvider().generateDoc(declarationAtCaret(), null)).isNull()
  }

  @Test
  fun testPlatformHighlightsUsagesWithoutServer(): Unit = onEdt {
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_REFERENCE)
    assertThat(HighlightUsagesHandler.createCustomHandler<PsiElement>(prisma.fixture.editor, prisma.fixture.file)).isNull()
  }

  @Test
  fun testUsagesOfReferenceHighlightedWhileServerSuppliesNavigation(): Unit = onEdt {
    serve(Prisma8ServerFeature.NAVIGATION)
    prisma.fixture.configureByText("contract.prisma", CONTRACT_WITH_REFERENCE)
    assertThat(highlightedUsages()).containsExactly("model <User> {", "author <User>")
  }

  @Test
  fun testUsagesOfDeclarationHighlightedWhileServerSuppliesNavigation(): Unit = onEdt {
    serve(Prisma8ServerFeature.NAVIGATION)
    val text = CONTRACT_WITH_REFERENCE.replace("<caret>", "").replace("model User", "model Us<caret>er")
    prisma.fixture.configureByText("contract.prisma", text)
    assertThat(highlightedUsages()).containsExactly("model <User> {", "author <User>")
  }

  /** Returns the line of each usage that the plugin highlights for the caret, with the usage in angle brackets. */
  private fun highlightedUsages(): List<String> {
    val handler = HighlightUsagesHandler.createCustomHandler<PsiElement>(prisma.fixture.editor, prisma.fixture.file)!!
    handler.computeUsages(handler.targets)
    val text = prisma.fixture.editor.document.text
    return (handler.writeUsages + handler.readUsages).sortedBy { it.startOffset }.map { range ->
      val lineStart = text.lastIndexOf('\n', range.startOffset) + 1
      val lineEnd = text.indexOf('\n', range.endOffset).takeIf { it >= 0 } ?: text.length
      (text.substring(lineStart, range.startOffset) + "<" + range.substring(text) + ">" + text.substring(range.endOffset, lineEnd)).trim()
    }
  }

  private fun onEdt(test: suspend () -> Unit): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) { test() }
  }

  private fun serve(vararg features: Prisma8ServerFeature) {
    Prisma8ServerState.getInstance(prisma.fixture.project).setServedFeaturesInTests(features.toSet(), prisma.fixture.testRootDisposable)
  }

  private fun configureReference(text: String): PrismaReferenceElement {
    prisma.fixture.configureByText("contract.prisma", text)
    return PsiTreeUtil.getParentOfType(elementAtCaret(), PrismaReferenceElement::class.java, false)!!
  }

  private fun declarationAtCaret(): PrismaModelDeclaration =
    PsiTreeUtil.getParentOfType(elementAtCaret(), PrismaModelDeclaration::class.java, false)!!

  private fun elementAtCaret(): PsiElement = prisma.fixture.file.findElementAt(prisma.fixture.caretOffset)!!

  private fun targetElement(): PsiElement? =
    TargetElementUtil.findTargetElement(prisma.fixture.editor, TargetElementUtil.getInstance().allAccepted)

  private fun errors(): List<String> = prisma.fixture.doHighlighting(HighlightSeverity.ERROR).map(HighlightInfo::getDescription)
}

private val CONTRACT_WITH_REFERENCE = """
  // use prisma-8
  model User {
    id Int @id
  }

  model Post {
    id     Int  @id
    author Us<caret>er
  }
""".trimIndent()

private val CONTRACT_WITH_DECLARATION = """
  // use prisma-8
  model Us<caret>er {
    id Int @id
  }
""".trimIndent()

private val CONTRACT_WITH_COMPLETION = """
  // use prisma-8
  model User {
    id Int @id
  }

  model Post {
    author <caret>
  }
""".trimIndent()

private val CONTRACT_WITH_SYNTAX_ERROR = """
  // use prisma-8
  model User {
    id Int @id(
  }
""".trimIndent()
