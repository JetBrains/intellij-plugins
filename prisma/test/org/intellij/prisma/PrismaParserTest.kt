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
  fun testContractModel() = parsing.doTest(true, true)

  @Test
  fun testContractErrors() = parsing.doTest(true, false)

  @Test
  fun testContractPrismaNextDirective() = parsing.doTest(true, true)

  @Test
  fun testContractGenericBlocks() = parsing.doTest(true, false)

  @Test
  fun testContractEnum() = parsing.doTest(true, true)

  @Test
  fun testContractNamespace() = parsing.doTest(true, false)

  @Test
  fun testContractTypes() = parsing.doTest(true, false)

  @Test
  fun testContractQualifiedTypes() = parsing.doTest(true, false)

  @Test
  fun testContractTypeAnnotations() = parsing.doTest(true, false)

  @Test
  fun testContractTaggedLiterals() = parsing.doTest(true, false)

  @Test
  fun testContractObjectLiterals() = parsing.doTest(true, false)

  @Test
  fun testContractMixins() = parsing.doTest(true, false)

  @Test
  fun testContractMultilineExpressions() = parsing.doTest(true, true)

  @Test
  fun testContractReferencePostgres() = parsing.doTest(true, true)

  @Test
  fun testContractReferenceMongo() = parsing.doTest(true, true)

  @Test
  fun testContractReferenceRc21Dates() = parsing.doTest(true, true)

  @Test
  fun testContractTypesInvalidMember() = parsing.doTest(true, false)

  @Test
  fun testContractGenericBlockForms() = parsing.doTest(true, false)

  @Test
  fun testContractEnumForms() = parsing.doTest(true, false)

  @Test
  fun testContractNullableListTrailingQuestion() = parsing.doTest(true, false)

  @Test
  fun testContractTaggedLiteralTrivia() = parsing.doTest(true, true)

  @Test
  fun testContractObjectLiteralNoColon() = parsing.doTest(true, false)

  @Test
  fun testContractMixinNames() = parsing.doTest(true, true)

  @Test
  fun testContractMixinErrors() = parsing.doTest(true, false)

  @Test
  fun testContractAttributeNames() = parsing.doTest(true, false)

  @Test
  fun testContractPathNewLine() = parsing.doTest(true, false)

  @Test
  fun testContractUnterminatedStrings() = parsing.doTest(true, false)

  @Test
  fun testContractObjectLiteralStringKeys() = parsing.doTest(true, false)

  @Test
  fun testContractCapabilities() = parsing.doTest(true, true)

  /**
   * As in the Prisma 8 parser, a `capabilities` block has no name and belongs at the top level.
   * A key is `prefix.name` on a line of its own, without a value.
   */
  @Test
  fun testContractCapabilitiesEdges() = doCasesTest()

  @Test
  fun testContractMissingBrace() = parsing.doTest(true, false)

  @Test
  fun testContractMixinInNamespace() = parsing.doTest(true, false)

  @Test
  fun testContractNestedReservedNamespace() = parsing.doTest(true, false)

  @Test
  fun testContractTypesNoBaseType() = parsing.doTest(true, true)

  /**
   * As in the Prisma 8 parser, an argument list keeps the arguments before the first one that fails.
   * An unclosed list of an attribute or a type consumes the rest of its line, so the next member parses.
   */
  @Test
  fun testContractArgumentsLeftover() = parsing.doTest(true, false)

  @Test
  fun testPrisma7ArgumentsLeftover() = parsing.doTest(true, false)

  /**
   * As in the Prisma 8 parser, a block comment that spans lines is a line break, so a path does not continue after it.
   */
  @Test
  fun testContractBlockComments() = parsing.doTest(true, false)

  @Test
  fun testPrisma7BlockComments() = parsing.doTest(true, false)

  /**
   * As in the Prisma 8 parser, a block without `}` takes the next declaration as members, and the `}` of that declaration closes it.
   * Known defect: at the end of the file, the error is a list of expected tokens, not an unterminated block error at the `{`.
   * In a namespace, that list names the Prisma 7 keywords `datasource`, `generator` and `view`.
   */
  @Test
  fun testContractUnclosedBlocks() = doCasesTest()

  /**
   * As in the Prisma 8 parser, a line that does not start a declaration is an unsupported declaration, also in a namespace.
   */
  @Test
  fun testContractTopLevelInvalid() = doCasesTest()

  /**
   * As in the Prisma 8 parser, text between the name and `{` makes the block header invalid, and the body lines become declarations.
   */
  @Test
  fun testContractHeaderJunk() = doCasesTest()

  /**
   * As in the Prisma 8 parser, an `@`, an open argument list or a `=` at the end of a line takes the next line.
   * Known defect: an open argument list also gets a list of expected tokens, in addition to the unexpected token error.
   */
  @Test
  fun testContractLineEndOpeners() = doCasesTest()

  /**
   * As in the Prisma 8 parser, an unclosed object literal can take the `}` of its block.
   */
  @Test
  fun testContractUnclosedObjects() = doCasesTest()

  /**
   * As in the Prisma 8 parser, an attribute without a name is an error, and a block attribute can share a line with a field.
   */
  @Test
  fun testContractAttributeEdges() = doCasesTest()

  /**
   * A list type without `]` is an error. The Prisma 8 parser accepts it.
   * Known defect: `Unsupported` without `(` is an error, and `Unsupported("x` gets no unterminated string error.
   * The Prisma 8 parser reads `Unsupported` as a type name.
   */
  @Test
  fun testContractTypeEdges() = doCasesTest()

  /**
   * An empty argument between two arguments and a named argument without a value are errors. The Prisma 8 parser accepts them.
   * As in the Prisma 8 parser, `(,)` and a trailing comma in an array are not errors.
   */
  @Test
  fun testContractArgumentEdges() = doCasesTest()

  /**
   * As in the Prisma 8 parser, a backslash continues a string on the next line, and an unterminated backtick string ends before a `}` line.
   */
  @Test
  fun testContractLiteralEdges() = doCasesTest()

  /**
   * As in the Prisma 8 parser, a mixin name must be on the line of the `mixin` keyword, unless `{` follows it.
   */
  @Test
  fun testContractMixinEdges() = doCasesTest()

  /**
   * As in the Prisma 8 parser, a namespace holds declarations only, and a nested namespace is an error.
   */
  @Test
  fun testContractNamespaceEdges() = doCasesTest()

  /**
   * Unlike the Prisma 8 parser, an unterminated block comment runs to the end of the file.
   * Known defect: an unterminated block comment or doc comment gets no error of its own.
   */
  @Test
  fun testContractCommentEdges() = doCasesTest()

  /**
   * As in the Prisma 8 parser, a whitespace character other than a space or a tab is an error.
   * Unlike the Prisma 8 parser, a line separator at the start of a line makes the full line an invalid member.
   */
  @Test
  fun testContractWhitespaceEdges() = doCasesTest()

  /**
   * A block without `}` takes the next declaration as members, as in a Prisma 8 file.
   */
  @Test
  fun testPrisma7UnclosedBlocks() = doCasesTest()

  /**
   * A block keyword with no space before the name is a generic block.
   * An enum without `{` keeps the name at the end of its header line, as a model does.
   * The parser gives an enum without a name no error. `PrismaDialectAnnotator` reports it in a Prisma 7 file.
   * A declaration with the name `mixin` is a declaration. It is a mixin only when a mixin name follows `mixin` on its line.
   */
  @Test
  fun testPrisma7HeaderEdges() = doCasesTest()

  /**
   * As in the Prisma 7 parser, a member of a Prisma 7 declaration stays on its line.
   * An `=`, an `@`, an open argument list, an open array or a field name at the end of a line is an error, and the next line starts the next member.
   * The end of the file ends a member as a line break does, with the same error.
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
