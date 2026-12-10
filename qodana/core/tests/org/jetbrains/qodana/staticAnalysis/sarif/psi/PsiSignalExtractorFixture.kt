package org.jetbrains.qodana.staticAnalysis.sarif.psi

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import org.jetbrains.annotations.TestOnly
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.StructuralFingerprintSignals
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.psi.PsiSignalExtractor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull

/**
 * Creates a [PsiSignalExtractorFixture] on [codeInsightFixture] for a per-language [PsiSignalExtractor] test.
 *
 * [fileName] is the name the snippets get. Its extension picks the language.
 * [anchorType] is the element a snippet anchors on by default, usually the `if` of the language.
 */
@TestOnly
fun psiSignalExtractorFixture(
  codeInsightFixture: TestFixture<out CodeInsightTestFixture>,
  fileName: String,
  anchorType: Class<out PsiElement>,
): TestFixture<PsiSignalExtractorFixture> = testFixture("psiSignalExtractorFixture") {
  initialized(PsiSignalExtractorFixture(codeInsightFixture.init(), fileName, anchorType)) {}
}

/**
 * Shared assertions for the per-language [PsiSignalExtractor] tests.
 *
 * The scope reads as `name:type`. Each member configures the snippet, and then reads the PSI in a read action.
 * Call the members off the EDT.
 */
@TestOnly
class PsiSignalExtractorFixture internal constructor(
  val fixture: CodeInsightTestFixture,
  private val fileName: String,
  private val anchorType: Class<out PsiElement>,
) {
  /** The scope signal at the default anchor, plus a shape. */
  fun assertScope(code: String, expected: String) {
    val signals = signalsOfAnchor(code)

    assertEquals(expected, signals.scope())
    assertNotNull(signals.astShape)
  }

  fun assertNoScope(code: String) {
    val signals = signalsOfAnchor(code)

    assertNull(signals.enclosingScopeName, "scope name was '${signals.enclosingScopeName}'")
    assertNull(signals.enclosingScopeType, "the type must not outlive the name")
    assertNotNull(signals.astShape, "the AST shape is still produced")
  }

  /** The scope of every anchor, in source order. Pins that two cases differ. */
  fun assertScopesOfAllAnchors(code: String, vararg expected: String) {
    val file = configure(code)
    val scopes = runReadActionBlocking {
      PsiTreeUtil.findChildrenOfType(file, anchorType).map { PsiSignalExtractor.extractSignals(it).scope() }
    }

    assertEquals(expected.toList(), scopes)
  }

  /** The scope at the [T] whose text equals [text], for a snippet with no anchor. */
  inline fun <reified T : PsiElement> assertScopeAt(code: String, text: String, expected: String) {
    assertEquals(expected, signalsAt(code, text, T::class.java).scope())
  }

  inline fun <reified T : PsiElement> assertNoScopeAt(code: String, text: String) {
    val signals = signalsAt(code, text, T::class.java)

    assertNull(signals.enclosingScopeName, "scope name was '${signals.enclosingScopeName}'")
    assertNull(signals.enclosingScopeType, "the type must not outlive the name")
  }

  /** Asserts the exact AST shape at the [T] whose text equals [text]. */
  inline fun <reified T : PsiElement> assertAstShapeIs(code: String, text: String, expected: String) {
    assertEquals(expected, astShapeAt<T>(code, text))
  }

  /**
   * Asserts the AST shape at the [T] whose text equals [text] does not reach [outerType].
   *
   * The exact shape text is brittle. The boundary is what the block-container checks decide.
   */
  inline fun <reified T : PsiElement> assertAstShapeStopsBefore(code: String, text: String, outerType: String) {
    val astShape = astShapeAt<T>(code, text)

    assertNotNull(astShape)
    assertFalse(astShape!!.startsWith(outerType), "the shape reached '$outerType': '$astShape'")
  }

  /**
   * The shape at [text] must be the same whether a name holds the lambda or not.
   *
   * Every language pins this. A lambda decides the scope name, and it must never decide the shape.
   */
  inline fun <reified T : PsiElement> assertShapeIgnoresTheBinding(
    boundCode: String,
    argumentCode: String,
    text: String,
  ) {
    val bound = astShapeAt<T>(boundCode, text)

    assertNotNull(bound)
    assertEquals(bound, astShapeAt<T>(argumentCode, text), "the shape must not depend on the binding")
  }

  inline fun <reified T : PsiElement> astShapeAt(code: String, text: String): String? =
    signalsAt(code, text, T::class.java).astShape

  /** The signals at the single element of [type] whose text equals [text]. */
  fun <T : PsiElement> signalsAt(code: String, text: String, type: Class<T>): StructuralFingerprintSignals {
    val file = configure(code)
    return runReadActionBlocking {
      val element = PsiTreeUtil.findChildrenOfType(file, type).firstOrNull { it.text == text }
      assertNotNull(element, "no ${type.simpleName} with text '$text'")

      PsiSignalExtractor.extractSignals(element!!)
    }
  }

  /** The signals at the first default anchor of [code]. */
  fun signalsOfAnchor(code: String): StructuralFingerprintSignals {
    val file = configure(code)
    return runReadActionBlocking {
      PsiSignalExtractor.extractSignals(PsiTreeUtil.findChildOfType(file, anchorType)!!)
    }
  }

  private fun configure(code: String): PsiFile = fixture.configureByText(fileName, code.trimIndent())
}

/** The scope signal as `name:type`. */
fun StructuralFingerprintSignals.scope(): String = "$enclosingScopeName:$enclosingScopeType"
