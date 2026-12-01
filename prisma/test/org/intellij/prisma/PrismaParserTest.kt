package org.intellij.prisma

import com.intellij.openapi.application.ReadAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.parsingFixture
import com.intellij.psi.impl.DebugUtil
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.intellij.prisma.lang.parser.PrismaParserDefinition
import org.junit.jupiter.api.Test

@TestApplication
class PrismaParserTest {
  companion object {
    private val projectFixture = projectFixture()
  }

  private val parsing by parsingFixture(projectFixture, getPrismaTestDataPath() + "/parser", "prisma", true, PrismaParserDefinition())

  @Test
  fun testPrismaFile() = parsing.doTest(true, true)

  @Test
  fun testUnsupportedType() = parsing.doTest(true, false)

  @Test
  fun testUnsupportedOptionalType() = parsing.doTest(true, true)

  @Test
  fun testUnsupportedOptionalListType() = parsing.doTest(true, true)

  @Test
  fun testUnsupportedListType() = parsing.doTest(true, true)

  /**
   * As in the Prisma 8 parser, an attribute name has at most one `.` segment, and each later segment is an error.
   */
  @Test
  fun testPathExpression() = parsing.doTest(true, false)

  @Test
  fun testViewDeclaration() = parsing.doTest(true, true)

  @Test
  fun testComments() = parsing.doTest(true, true)

  /**
   * A broken Prisma 7 file takes the recovery of the Prisma 8 parser, except that a member stays on its line.
   */
  @Test
  fun testPrisma7Recovery() = parsing.doTest(true, false)

  @Test
  fun testPrisma7ArgumentsLeftover() = parsing.doTest(true, false)

  @Test
  fun testPrisma7BlockComments() = parsing.doTest(true, false)

  /**
   * A block without `}` takes the next declaration as members, as in a Prisma 8 file.
   */
  @Test
  fun testPrisma7UnclosedBlocks() = doCasesTest()

  /**
   * A block keyword with no space before the name is a generic block.
   * An enum without `{` keeps the name at the end of its header line, as a model does.
   * The parser gives an enum without a name no error. `PrismaDialectAnnotator` reports it in a Prisma 7 file.
   */
  @Test
  fun testPrisma7HeaderEdges() = doCasesTest()

  /**
   * As in the Prisma 7 parser, a member of a Prisma 7 declaration stays on its line.
   * An `=`, an `@`, an open argument list, an open array or a field name at the end of a line is an error, and the next line starts the next member.
   */
  @Test
  fun testPrisma7LineEndEdges() = doCasesTest()

  /**
   * Known defect: the Prisma 7 lexer does not count braces. After a nested `}`, a field named `type`, `model`, `enum`, `view` or `datasource` is an error.
   * In a namespace, the first `view` is a generic block, and a `view` after a nested `}` is a view declaration.
   */
  @Test
  fun testPrisma7BraceDepth() = doCasesTest()

  /**
   * Known defect: the Prisma 7 lexer makes `Unsupported` a keyword everywhere.
   * So `Unsupported` as a field name, an enum value or a model name is an error. The Prisma 7 parser accepts these names.
   */
  @Test
  fun testPrisma7UnsupportedEdges() = doCasesTest()

  /**
   * Numbers with an exponent, a sign or a hex prefix, and strings with single quotes or backticks are errors in a Prisma 7 file.
   */
  @Test
  fun testPrisma7LiteralEdges() = doCasesTest()

  /**
   * An entry of a `datasource` or a `generator` block without `=` or with extra values is an invalid block entry.
   */
  @Test
  fun testPrisma7ConfigEdges() = doCasesTest()

  /**
   * The parser does not read the directive, so Prisma 8 blocks parse in a Prisma 7 file with no error.
   * Prisma 8 values, such as `+1` and tagged literals, are errors.
   */
  @Test
  fun testPrisma7Prisma8Syntax() = doCasesTest()

  /**
   * Parses each case of `<test name>.prisma` as a separate file, and compares the trees with `<test name>.txt`.
   * A `// ---` line ends the header and each case. Each case starts with the header, so a contract case keeps the directive.
   * Each case has its own end of file, and an error in one case cannot change the tree of the next case.
   */
  private fun doCasesTest() {
    val parts = parsing.loadFile("${parsing.testName}.prisma").split(CASE_SEPARATOR)
    val header = parts.first()
    val trees = parts.drop(1).mapIndexed { index, case ->
      val file = parsing.parseFile("case$index", header + case.trim('\n'))
      val tree = ReadAction.computeBlocking<String, RuntimeException> { DebugUtil.psiToString(file, true, false) }
      "Case ${index + 1}\n$tree"
    }
    parsing.checkResult(trees.joinToString("\n"))
  }
}

private val CASE_SEPARATOR = Regex("^// ---\n?", RegexOption.MULTILINE)
