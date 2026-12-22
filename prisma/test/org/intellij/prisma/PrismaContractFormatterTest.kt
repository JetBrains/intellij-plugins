// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.application.options.CodeStyle
import com.intellij.openapi.application.EDT
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.intellij.prisma.lang.PrismaLanguage
import org.junit.jupiter.api.Test

/**
 * The native formatter on a contract gives the result of the Prisma 8 formatter.
 * The test data are the formatter fixtures of prisma/orm (psl-parser/test/format/fixtures), with the directive added.
 * capabilities, mixins, nullableListRoundTrip, and viewAndEnumMember join the cases of the inline formatter tests with the same names.
 * Only alignmentDeepComment, alignmentRisingWidths, attributeNameSpace, continuationDepth, docCommentDepth, headerCommentBlankLines,
 * and lineCommentBeforeBracket are not from prisma/orm.
 * They check the emit.ts rules for a comment inside a field, for fields that are each wider than the one before, for a space after `@`,
 * for several comments in a member, for a comment after `{`, and for a bracket or a comma after a line comment.
 * docCommentDepth checks that a doc comment in a member counts as each other comment.
 * In alignmentDeepComment, the name of a field with a comment inside is wider than the type column.
 * The Prisma 8 formatter removes the space before the type there, which breaks the field, and the native formatter keeps it.
 * The fixture header-comment-before-brace of prisma/orm has no test: the Prisma 8 formatter moves a comment from before `{` to after it,
 * and a platform formatter changes only the whitespace.
 * The IntelliJ option "Add a space at line comment start" on reformat adds a space after `//`,
 * so the expected results have that space. The `NoCommentSpace` tests turn the option off and expect the Prisma 8 result as it is.
 */
@TestApplication
class PrismaContractFormatterTest {
  private val prisma: PrismaFixture by prismaFixture("formatter/contract")

  @Test
  fun testAlignmentDeepComment() = doTest()

  @Test
  fun testAlignmentModel() = doTest()

  @Test
  fun testAlignmentRisingWidths() = doTest()

  @Test
  fun testAlignmentTrivia() = doTest()

  @Test
  fun testAlignmentWidths() = doTest()

  @Test
  fun testAttributeNameSpace() = doTest()

  @Test
  fun testBlankLines() = doTest()

  @Test
  fun testBlockAttributeSpacing() = doTest()

  @Test
  fun testBlockAttributes() = doTest()

  @Test
  fun testBlockComments() = doTest()

  @Test
  fun testBlockSeparation() = doTest()

  @Test
  fun testCapabilities() = doTest()

  @Test
  fun testCommentsPreserved() = doTest()

  @Test
  fun testContinuationDepth() = doTest()

  @Test
  fun testDanglingComments() = doTest()

  @Test
  fun testDocCommentDepth() = doTest()

  @Test
  fun testEnumAndGenericBlock() = doTest()

  @Test
  fun testGenericBlocks() = doTest()

  @Test
  fun testHeaderCommentBlankLines() = doTest()

  @Test
  fun testInlineCommentAfterEquals() = doTest()

  @Test
  fun testInlineCommentArgList() = doTest()

  @Test
  fun testInlineCommentHardBreak() = doTest()

  @Test
  fun testInlineCommentHardBreakNoCommentSpace() = doTestWithoutCommentSpace("inlineCommentHardBreak")

  @Test
  fun testKitchenSink() = doTest()

  @Test
  fun testLeadingComments() = doTest()

  @Test
  fun testLeadingCommentsNoCommentSpace() = doTestWithoutCommentSpace("leadingComments")

  @Test
  fun testLineCommentBeforeBracket() = doTest()

  @Test
  fun testListValueSpacing() = doTest()

  @Test
  fun testMemberPaths() = doTest()

  @Test
  fun testMixins() = doTest()

  @Test
  fun testNamedTypeInlineBreak() = doTest()

  @Test
  fun testNamedTypeInlineBreakNoCommentSpace() = doTestWithoutCommentSpace("namedTypeInlineBreak")

  @Test
  fun testNullableListRoundTrip() = doTest()

  @Test
  fun testStructuralEmit() = doTest()

  @Test
  fun testTaggedLiteral() = doTest()

  @Test
  fun testTopLevelBlankCollapse() = doTest()

  @Test
  fun testTrailingComments() = doTest()

  @Test
  fun testTypeAnnotations() = doTest()

  @Test
  fun testTypeAnnotationsElementNullable() = doTest()

  @Test
  fun testTypesNamespacedConstructor() = doTest()

  @Test
  fun testViewAndEnumMember() = doTest()

  private fun doTest() {
    val name = prisma.getTestName(true)
    doTest(name, "${name}_after.prisma")
  }

  private fun doTestWithoutCommentSpace(name: String) {
    val project = prisma.fixture.project
    CodeStyle.doWithTemporarySettings(project, CodeStyle.getSettings(project)) { settings ->
      settings.getCommonSettings(PrismaLanguage).LINE_COMMENT_ADD_SPACE_ON_REFORMAT = false
      doTest(name, "${name}_noCommentSpace_after.prisma")
    }
  }

  private fun doTest(name: String, expectedFile: String): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      val file = prisma.fixture.configureByFile("$name.prisma")
      WriteCommandAction.runWriteCommandAction(prisma.fixture.project) {
        CodeStyleManager.getInstance(prisma.fixture.project).reformat(file)
      }
      prisma.fixture.checkResultByFile(expectedFile)
    }
  }
}
