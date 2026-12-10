package org.jetbrains.qodana.jvm.kotlin.psi

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.StructuralFingerprintSignals
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.psi.PsiSignalExtractor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Verifies [PsiSignalExtractor] over real Kotlin PSI.
 *
 * Kotlin reaches an unnamed scope by two routes. A lambda is a `KtLambdaExpression`, and an anonymous
 * `fun() {}` is a [org.jetbrains.kotlin.psi.KtNamedFunction] with no name. Either one takes the name of the
 * property that holds it. With no property, the walk continues to the enclosing named function.
 */
@TestApplication
class KotlinPsiSignalExtractorTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  /** A named function keeps reporting its own name. */
  @Test
  fun testNamedFunctionReportsItself(): Unit = assertScope(
    """
    fun handler() {
      if (x != y) {
        report()
      }
    }
    """,
    "handler",
  )

  /** A class member function keeps reporting its own name. */
  @Test
  fun testClassMethodReportsItself(): Unit = assertScope(
    """
    class Router {
      fun handle() {
        if (x != y) {
          report()
        }
      }
    }
    """,
    "handle",
  )

  /** A lambda is not a function declaration, so the walk passes through it to the named function. */
  @Test
  fun testLambdaInsideNamedFunctionReportsFunction(): Unit = assertScope(
    """
    fun handler() {
      items.forEach {
        if (x != y) {
          report()
        }
      }
    }
    """,
    "handler",
  )

  /** An anonymous `fun() {}` has no name, so the property that holds it labels the scope. */
  @Test
  fun testAnonymousFunctionInsideNamedFunctionReportsProperty(): Unit = assertScope(
    """
    fun handler() {
      val inner = fun() {
        if (x != y) {
          report()
        }
      }
      inner()
    }
    """,
    "inner",
  )

  /** A lambda held by a top-level `val`. The property labels the scope, as it does in JS. */
  @Test
  fun testLambdaAssignedToTopLevelValReportsProperty(): Unit = assertScope(
    """
    val a = {
      if (x != y) {
        report()
      }
    }
    """,
    "a",
  )

  /** The same for an anonymous `fun() {}` held by a top-level `val`. */
  @Test
  fun testAnonymousFunctionAssignedToTopLevelValReportsProperty(): Unit = assertScope(
    """
    val a = fun() {
      if (x != y) {
        report()
      }
    }
    """,
    "a",
  )

  /** An assignment binds a name too, so a lambda written to an existing variable reports it. */
  @Test
  fun testLambdaAssignedToExistingVariableReportsTheName(): Unit = assertScope(
    """
    fun handler() {
      var h: (() -> Unit)? = null
      h = {
        if (x != y) {
          report()
        }
      }
    }
    """,
    "h",
  )

  /** The same for an anonymous `fun() {}`. */
  @Test
  fun testAnonymousFunctionAssignedToExistingVariableReportsTheName(): Unit = assertScope(
    """
    fun handler() {
      var h: (() -> Unit)? = null
      h = fun() {
        if (x != y) {
          report()
        }
      }
    }
    """,
    "h",
  )

  /** A qualified target reports the plain name, never the qualifier, as Java and JS report it. */
  @Test
  fun testLambdaAssignedToPropertyReportsThePlainName(): Unit = assertScope(
    """
    class Holder {
      var f: (() -> Unit)? = null

      fun handler() {
        this.f = {
          if (x != y) {
            report()
          }
        }
      }
    }
    """,
    "f",
  )

  /** Only `=` binds. A `+=` reads the target and writes it back, so it labels nothing. */
  @Test
  fun testCompoundAssignmentReportsEnclosingFunction(): Unit = assertScope(
    """
    fun handler() {
      var total = 0
      total += items.sumOf { if (x != y) 1 else 2 }
    }
    """,
    "handler",
  )

  /** A trailing-lambda call with no binding and no named ancestor. Nothing can label this scope. */
  @Test
  fun testUnboundLambdaReportsNoScope(): Unit = assertNoScope(
    """
    items.forEach {
      if (x != y) {
        report()
      }
    }
    """
  )

  /** A top-level property initializer sits in no scope at all. A property in a class would report the class. */
  @Test
  fun testTopLevelPropertyReportsNoScope(): Unit = assertNoScope(
    """
    val a = if (x != y) 1 else 2
    """
  )

  // --- astShape. A lambda is a scope now, so it is also a boundary of the astShape walk. ---

  /** A statement in a lambda block. The block was always a boundary, so the shape does not change. */
  @Test
  fun testAstShapeOfStatementInLambdaBlock(): Unit = assertSig<KtCallExpression>(
    """
    fun handler() {
      items.forEach {
        report()
      }
    }
    """,
    "CALL_EXPRESSION(REFERENCE_EXPRESSION(IDENTIFIER),VALUE_ARGUMENT_LIST)  [scope=handler:FUNCTION]",
    text = "report()",
  )

  /** The lambda itself. It is a scope now, so it reports its own shape at depth 1. */
  @Test
  fun testAstShapeOfLambdaItself(): Unit = assertSig<KtLambdaExpression>(
    """
    val a = {
      report()
    }
    """,
    "LAMBDA_EXPRESSION(FUNCTION_LITERAL)  [scope=a:LAMBDA_EXPRESSION]",
  )

  /** The body of a lambda. The walk stops under the lambda instead of leaving it. */
  @Test
  fun testAstShapeOfLambdaBody(): Unit = assertSig<KtBlockExpression>(
    """
    val a = {
      report()
    }
    """,
    "FUNCTION_LITERAL(BLOCK(CALL_EXPRESSION))  [scope=a:LAMBDA_EXPRESSION]",
  )

  /** A lambda argument with no property. The shape is the lambda, and the scope is the outer function. */
  @Test
  fun testAstShapeOfLambdaArgument(): Unit = assertSig<KtLambdaExpression>(
    """
    fun handler() {
      items.forEach {
        report()
      }
    }
    """,
    "LAMBDA_EXPRESSION(FUNCTION_LITERAL)  [scope=handler:FUNCTION]",
  )

  /** Pins `astShape` with the scope, in the format `astShape  [scope=name:type]`. */
  private inline fun <reified T : PsiElement> assertSig(code: String, expected: String, text: String? = null) {
    val file = myFixture.configureByText("sample.kt", code.trimIndent())
    val element = runReadActionBlocking {
      val candidates = PsiTreeUtil.findChildrenOfType(file, T::class.java)
      if (text == null) candidates.firstOrNull() else candidates.firstOrNull { it.text == text }
    }
    assertNotNull(element, "no ${T::class.simpleName}" + (text?.let { " with text '$it'" } ?: ""))

    val signals = runReadActionBlocking { PsiSignalExtractor.extractSignals(element!!) }
    assertEquals(expected, "${signals.astShape ?: "-"}  [scope=${signals.enclosingScopeName ?: "-"}:${signals.enclosingScopeType ?: "-"}]")
  }

  // --- An accessor and a constructor are scopes too, so a member names them instead of the class. ---

  /** A getter with a block body. The property names the scope, never the class that holds it. */
  @Test
  fun testGetterReportsProperty(): Unit = assertSig<KtIfExpression>(
    """
    class Holder {
      val value: Int
        get() {
          if (x != y) {
            report()
          }
          return 1
        }
    }
    """,
    "IF(if,CONDITION(BINARY_EXPRESSION),THEN(BLOCK))  [scope=value:PROPERTY_ACCESSOR]",
  )

  /** The same for an expression-bodied getter. */
  @Test
  fun testExpressionGetterReportsProperty(): Unit = assertSig<KtIfExpression>(
    """
    class Holder {
      val value: Int get() = if (x != y) 1 else 2
    }
    """,
    "IF(if,CONDITION(BINARY_EXPRESSION),THEN,else,ELSE)  [scope=value:PROPERTY_ACCESSOR]",
  )

  /** A setter reports the same property. A getter and a setter of one property share the scope. */
  @Test
  fun testSetterReportsProperty(): Unit = assertSig<KtIfExpression>(
    """
    class Holder {
      var value: Int = 0
        set(v) {
          if (x != y) {
            report()
          }
        }
    }
    """,
    "IF(if,CONDITION(BINARY_EXPRESSION),THEN(BLOCK))  [scope=value:PROPERTY_ACCESSOR]",
  )

  /** A secondary constructor carries the name of its class, with its own element type. */
  @Test
  fun testSecondaryConstructorReportsClass(): Unit = assertSig<KtIfExpression>(
    """
    class Holder {
      constructor(a: Int) {
        if (x != y) {
          report()
        }
      }
    }
    """,
    "IF(if,CONDITION(BINARY_EXPRESSION),THEN(BLOCK))  [scope=Holder:SECONDARY_CONSTRUCTOR]",
  )

  /** An `init { }` block takes the class name, and its element type keeps it apart from the class body. */
  @Test
  fun testInitBlockReportsClassWithItsOwnType(): Unit = assertSig<KtIfExpression>(
    """
    class Holder {
      init {
        if (x != y) {
          report()
        }
      }
    }
    """,
    "IF(if,CONDITION(BINARY_EXPRESSION),THEN(BLOCK))  [scope=Holder:CLASS_INITIALIZER]",
  )

  /** A lambda in a default value of the primary constructor stops at the constructor, not at the class. */
  @Test
  fun testLambdaInPrimaryConstructorDefaultReportsConstructor(): Unit = assertSig<KtIfExpression>(
    """
    class Holder(val f: () -> Int = { if (x != y) 1 else 2 })
    """,
    "IF(if,CONDITION(BINARY_EXPRESSION),THEN,else,ELSE)  [scope=Holder:PRIMARY_CONSTRUCTOR]",
  )

  /** A lambda in a getter stops at the accessor, so it reports the property, as the getter body does. */
  @Test
  fun testLambdaInGetterReportsProperty(): Unit = assertSig<KtIfExpression>(
    """
    class Holder {
      val value: Int
        get() = items.map { if (x != y) 1 else 2 }.first()
    }
    """,
    "IF(if,CONDITION(BINARY_EXPRESSION),THEN,else,ELSE)  [scope=value:PROPERTY_ACCESSOR]",
  )

  // region the lambda shape contract, kept in sync with every other language

  /** A lambda bounds the shape walk. The shape describes the call, never the binding around it. */
  @Test
  fun testShapeInsideBoundLambdaStopsAtTheLambda(): Unit = assertSig<KtCallExpression>(
    """
    fun bar() { val f = { weigh(1) } }
    """,
    "CALL_EXPRESSION(REFERENCE_EXPRESSION(IDENTIFIER),VALUE_ARGUMENT_LIST(VALUE_ARGUMENT))  [scope=f:LAMBDA_EXPRESSION]",
    text = "weigh(1)",
  )

  /** The same lambda as a trailing argument gives the same shape, and the enclosing function names it. */
  @Test
  fun testShapeInsideUnboundLambdaStopsAtTheLambda(): Unit = assertSig<KtCallExpression>(
    """
    fun bar() { run { weigh(1) } }
    """,
    "CALL_EXPRESSION(REFERENCE_EXPRESSION(IDENTIFIER),VALUE_ARGUMENT_LIST(VALUE_ARGUMENT))  [scope=bar:FUNCTION]",
    text = "weigh(1)",
  )

  /** The invariant the two tests above pin by value. A drift here breaks the baseline of every language. */
  @Test
  fun testShapeDoesNotDependOnTheLambdaBinding() {
    val bound = astShapeOf<KtCallExpression>("bound.kt", "fun bar() { val f = { weigh(1) } }", "weigh(1)")

    assertNotNull(bound)
    assertEquals(bound, astShapeOf<KtCallExpression>("argument.kt", "fun bar() { run { weigh(1) } }", "weigh(1)"), "the shape must not depend on the binding")
  }

  /** The AST shape at the [T] whose text equals [text]. Each snippet needs its own [fileName]. */
  private inline fun <reified T : PsiElement> astShapeOf(fileName: String, code: String, text: String): String? {
    val file = myFixture.configureByText(fileName, code)
    val element = runReadActionBlocking { PsiTreeUtil.findChildrenOfType(file, T::class.java).firstOrNull { it.text == text } }
    assertNotNull(element, "no ${T::class.simpleName} with text '$text'")

    return runReadActionBlocking { PsiSignalExtractor.extractSignals(element!!).astShape }
  }

  // endregion

  private fun assertScope(code: String, expectedName: String) {
    val signals = signalsOfFirstIf(code)

    assertEquals(expectedName, signals.enclosingScopeName, "scope was '${signals.enclosingScopeName}:${signals.enclosingScopeType}'")
    assertNotNull(signals.enclosingScopeType, "the type must accompany the name")
    assertNotNull(signals.astShape)
  }

  private fun assertNoScope(code: String) {
    val signals = signalsOfFirstIf(code)

    assertNull(signals.enclosingScopeName, "scope name was '${signals.enclosingScopeName}'")
    assertNull(signals.enclosingScopeType, "the type must not outlive the name")
    assertNotNull(signals.astShape, "the AST shape is still produced")
  }

  private fun signalsOfFirstIf(code: String): StructuralFingerprintSignals {
    val file = myFixture.configureByText("sample.kt", code.trimIndent())
    return runReadActionBlocking {
      val ifExpression = PsiTreeUtil.findChildOfType(file, KtIfExpression::class.java)!!
      PsiSignalExtractor.extractSignals(ifExpression)
    }
  }
}
