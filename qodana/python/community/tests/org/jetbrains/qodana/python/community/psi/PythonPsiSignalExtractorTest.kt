package org.jetbrains.qodana.python.community.psi

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.python.psi.PyCallExpression
import com.jetbrains.python.psi.PyFunction
import com.jetbrains.python.psi.PyIfStatement
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.psi.PsiSignalExtractor
import org.jetbrains.qodana.staticAnalysis.sarif.psi.psiSignalExtractorFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Verifies [PsiSignalExtractor] over real Python PSI.
 *
 * Python names every `def`. The part that needs care is the set of block containers, which decides
 * where the AST shape walk stops.
 */
@TestApplication
class PythonPsiSignalExtractorTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val extractor by psiSignalExtractorFixture(sharedCodeInsightFixture(projectFixture), "sample.py", PyIfStatement::class.java)

  // region a named scope

  @Test
  fun testFunctionReportsItsName(): Unit = extractor.assertScope(
    """
    def handler(a, b):
        if a != b:
            report()
    """,
    "handler:Py:FUNCTION_DECLARATION",
  )

  @Test
  fun testAsyncFunctionReportsItsName(): Unit = extractor.assertScope(
    """
    async def handler(a, b):
        if a != b:
            report()
    """,
    "handler:Py:FUNCTION_DECLARATION",
  )

  @Test
  fun testMethodReportsItsName(): Unit = extractor.assertScope(
    """
    class Holder:
        def handle(self, a, b):
            if a != b:
                report()
    """,
    "handle:Py:FUNCTION_DECLARATION",
  )

  /** The nearest scope wins, so an inner function hides the outer one. */
  @Test
  fun testNestedFunctionReportsTheInnerFunction(): Unit = extractor.assertScope(
    """
    def outer():
        def inner(a, b):
            if a != b:
                report()
        inner(1, 2)
    """,
    "inner:Py:FUNCTION_DECLARATION",
  )

  /** A problem in the class body, outside any method, reports the class. */
  @Test
  fun testClassBodyReportsTheClass(): Unit = extractor.assertScope(
    """
    class Holder:
        if a != b:
            report()
    """,
    "Holder:Py:CLASS_DECLARATION",
  )

  /** A decorator belongs to the function, so a problem there keeps the function. */
  @Test
  fun testDecoratorReportsTheFunction(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    @route(build())
    def handler():
        pass
    """,
    "build()",
    "handler:Py:FUNCTION_DECLARATION",
  )

  /** A problem reported on the function itself, not inside it. The walk starts at the element. */
  @Test
  fun testProblemOnTheFunctionReportsThatFunction(): Unit = extractor.assertScopeAt<PyFunction>(
    """
    def handler():
        report()
    """,
    "def handler():\n    report()",
    "handler:Py:FUNCTION_DECLARATION",
  )

  @Test
  fun testModuleLevelProblemReportsNoScope(): Unit = extractor.assertNoScope(
    """
    if a != b:
        report()
    """,
  )

  // endregion

  // region a lambda stays transparent

  /** A lambda with no name reports the enclosing function, never the lambda. */
  @Test
  fun testLambdaReportsEnclosingFunction(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    def handler(items):
        return sorted(items, key=lambda item: weigh(item))
    """,
    "weigh(item)",
    "handler:Py:FUNCTION_DECLARATION",
  )

  /** A lambda in a conditional. The binding walk passes the conditional and finds the name. */
  @Test
  fun testLambdaInsideConditionalReportsTheName(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    def handler(c):
        pick = (lambda item: weigh(item)) if c else None
        return pick
    """,
    "weigh(item)",
    "pick:Py:LAMBDA_EXPRESSION",
  )

  /** A lambda in parentheses. The walk passes them too. */
  @Test
  fun testParenthesizedLambdaReportsTheName(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    def handler():
        pick = (lambda item: weigh(item))
        return pick
    """,
    "weigh(item)",
    "pick:Py:LAMBDA_EXPRESSION",
  )

  /** An attribute assignment binds the plain attribute name, never the receiver. */
  @Test
  fun testLambdaAssignedToAttributeReportsThePlainName(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    class Holder:
        def install(self):
            self.pick = lambda item: weigh(item)
    """,
    "weigh(item)",
    "pick:Py:LAMBDA_EXPRESSION",
  )

  /** A lambda in a dict literal. The binding walk passes the literal and finds the name. */
  @Test
  fun testLambdaInsideDictLiteralReportsTheBinding(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    def handler():
        table = {"a": lambda item: weigh(item)}
        return table
    """,
    "weigh(item)",
    "table:Py:LAMBDA_EXPRESSION",
  )

  /** Several targets name no single holder, so the lambda stays unnamed. */
  @Test
  fun testChainedAssignmentReportsEnclosingFunction(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    def handler():
        a = b = lambda item: weigh(item)
        return a
    """,
    "weigh(item)",
    "handler:Py:FUNCTION_DECLARATION",
  )

  /** A lambda that a name holds is a scope, so it reports that name. */
  @Test
  fun testLambdaBoundToVariableReportsTheName(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    def handler():
        pick = lambda item: weigh(item)
        return pick(1)
    """,
    "weigh(item)",
    "pick:Py:LAMBDA_EXPRESSION",
  )

  /** A bound lambda at module level reports its name, where it used to report nothing. */
  @Test
  fun testModuleLevelBoundLambdaReportsTheName(): Unit = extractor.assertScopeAt<PyCallExpression>(
    """
    pick = lambda item: weigh(item)
    """,
    "weigh(item)",
    "pick:Py:LAMBDA_EXPRESSION",
  )

  // endregion

  // region the collection containers

  /**
   * The reported gap. A comprehension builds a collection, so the walk stops at it and serializes the
   * element inside. Without the rule the walk runs past the comprehension and up to the statement.
   */
  @Test
  fun testAstShapeInsideListComprehensionStopsAtTheComprehension(): Unit = extractor.assertAstShapeIs<PyCallExpression>(
    """
    def handler(items):
        return [weigh(x) for x in items]
    """,
    "weigh(x)",
    "Py:CALL_EXPRESSION(Py:REFERENCE_EXPRESSION(Py:IDENTIFIER),Py:ARGUMENT_LIST)",
  )

  @Test
  fun testAstShapeInsideSetComprehensionStopsAtTheComprehension(): Unit = extractor.assertAstShapeIs<PyCallExpression>(
    """
    def handler(items):
        return {weigh(x) for x in items}
    """,
    "weigh(x)",
    "Py:CALL_EXPRESSION(Py:REFERENCE_EXPRESSION(Py:IDENTIFIER),Py:ARGUMENT_LIST)",
  )

  @Test
  fun testAstShapeInsideGeneratorStopsAtTheGenerator(): Unit = extractor.assertAstShapeIs<PyCallExpression>(
    """
    def handler(items):
        return sum(weigh(x) for x in items)
    """,
    "weigh(x)",
    "Py:CALL_EXPRESSION(Py:REFERENCE_EXPRESSION(Py:IDENTIFIER),Py:ARGUMENT_LIST)",
  )

  /** A dict comprehension holds a key and a value, so the walk stops one level higher. */
  @Test
  fun testAstShapeInsideDictComprehensionStopsAtTheComprehension(): Unit = extractor.assertAstShapeIs<PyCallExpression>(
    """
    def handler(items):
        return {x: weigh(x) for x in items}
    """,
    "weigh(x)",
    "Py:KEY_VALUE_EXPRESSION(Py:CALL_EXPRESSION(Py:REFERENCE_EXPRESSION,Py:ARGUMENT_LIST))",
  )

  /** A comprehension and a list literal hold the same call, so the two shapes must agree. */
  @Test
  fun testComprehensionAndListLiteralStopAtTheSameDepth() {
    val inComprehension = extractor.astShapeAt<PyCallExpression>(
      """
      def handler(items):
          return [weigh(x) for x in items]
      """,
      "weigh(x)",
    )
    val inLiteral = extractor.astShapeAt<PyCallExpression>(
      """
      def handler(items):
          return [weigh(x), weigh(y)]
      """,
      "weigh(x)",
    )

    assertEquals(inLiteral, inComprehension)
  }

  // endregion

  // region the containers that already worked

  @Test
  fun testAstShapeInsideListLiteralStopsAtTheLiteral(): Unit = extractor.assertAstShapeStopsBefore<PyCallExpression>(
    """
    def handler():
        return [weigh(1), weigh(2)]
    """,
    "weigh(1)",
    "Py:RETURN_STATEMENT",
  )

  @Test
  fun testAstShapeInsideDictLiteralStopsAtTheLiteral(): Unit = extractor.assertAstShapeStopsBefore<PyCallExpression>(
    """
    def handler():
        return {"a": weigh(1)}
    """,
    "weigh(1)",
    "Py:RETURN_STATEMENT",
  )

  @Test
  fun testAstShapeInsideSetLiteralStopsAtTheLiteral(): Unit = extractor.assertAstShapeStopsBefore<PyCallExpression>(
    """
    def handler():
        return {weigh(1), weigh(2)}
    """,
    "weigh(1)",
    "Py:RETURN_STATEMENT",
  )

  @Test
  fun testAstShapeInsideTupleStopsAtTheTuple(): Unit = extractor.assertAstShapeStopsBefore<PyCallExpression>(
    """
    def handler():
        return weigh(1), weigh(2)
    """,
    "weigh(1)",
    "Py:RETURN_STATEMENT",
  )

  @Test
  fun testAstShapeInsideMatchCaseStopsAtTheCase(): Unit = extractor.assertAstShapeStopsBefore<PyCallExpression>(
    """
    def pick(v):
        match v:
            case 1:
                weigh(1)
    """,
    "weigh(1)",
    "Py:MATCH_STATEMENT",
  )

  /** A wildcard `case _` is a [com.jetbrains.python.psi.PyCaseClause] too. */
  @Test
  fun testAstShapeInsideWildcardCaseStopsAtTheCase(): Unit = extractor.assertAstShapeStopsBefore<PyCallExpression>(
    """
    def pick(v):
        match v:
            case 1:
                weigh(1)
            case _:
                weigh(2)
    """,
    "weigh(2)",
    "Py:MATCH_STATEMENT",
  )

  // endregion

  // region the lambda shape contract, kept in sync with every other language

  /** A lambda bounds the shape walk. The shape describes the call, never the binding around it. */
  @Test
  fun testShapeInsideBoundLambdaStopsAtTheLambda(): Unit = extractor.assertAstShapeIs<PyCallExpression>(
    """
    def handler():
        pick = lambda i: weigh(i)
    """,
    "weigh(i)",
    "Py:CALL_EXPRESSION(Py:REFERENCE_EXPRESSION(Py:IDENTIFIER),Py:ARGUMENT_LIST)",
  )

  /** The same lambda as an argument gives the same shape. */
  @Test
  fun testShapeInsideUnboundLambdaStopsAtTheLambda(): Unit = extractor.assertAstShapeIs<PyCallExpression>(
    """
    def handler(items):
        return sorted(items, key=lambda i: weigh(i))
    """,
    "weigh(i)",
    "Py:CALL_EXPRESSION(Py:REFERENCE_EXPRESSION(Py:IDENTIFIER),Py:ARGUMENT_LIST)",
  )

  /** The invariant the two tests above pin by value. A drift here breaks the baseline of every language. */
  @Test
  fun testShapeDoesNotDependOnTheLambdaBinding(): Unit = extractor.assertShapeIgnoresTheBinding<PyCallExpression>(
    """
    def handler():
        pick = lambda i: weigh(i)
    """,
    """
    def handler(items):
        return sorted(items, key=lambda i: weigh(i))
    """,
    "weigh(i)",
  )

  // endregion

  @Test
  fun testProblemElementTypeOfAnIf() {
    val signals = extractor.signalsOfAnchor(
      """
      def handler(a, b):
          if a != b:
              report()
      """
    )

    assertEquals("Py:IF_STATEMENT", signals.problemElementType)
  }

}
