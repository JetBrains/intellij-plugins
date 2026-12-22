// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.application.options.CodeStyle
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.codeStyle.CodeStyleManager
import org.intellij.prisma.lang.PrismaLanguage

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
class PrismaContractFormatterTest : PrismaTestCase("formatter/contract") {
  fun testAlignmentDeepComment() = doTest()

  fun testAlignmentModel() = doTest()

  fun testAlignmentRisingWidths() = doTest()

  fun testAlignmentTrivia() = doTest()

  fun testAlignmentWidths() = doTest()

  fun testAttributeNameSpace() = doTest()

  fun testBlankLines() = doTest()

  fun testBlockAttributeSpacing() = doTest()

  fun testBlockAttributes() = doTest()

  fun testBlockComments() = doTest()

  fun testBlockSeparation() = doTest()

  fun testCapabilities() = doTest()

  fun testCommentsPreserved() = doTest()

  fun testContinuationDepth() = doTest()

  fun testDanglingComments() = doTest()

  fun testDocCommentDepth() = doTest()

  fun testEnumAndGenericBlock() = doTest()

  fun testGenericBlocks() = doTest()

  fun testHeaderCommentBlankLines() = doTest()

  fun testInlineCommentAfterEquals() = doTest()

  fun testInlineCommentArgList() = doTest()

  fun testInlineCommentHardBreak() = doTest()

  fun testInlineCommentHardBreakNoCommentSpace() = doTestWithoutCommentSpace("inlineCommentHardBreak")

  fun testKitchenSink() = doTest()

  fun testLeadingComments() = doTest()

  fun testLeadingCommentsNoCommentSpace() = doTestWithoutCommentSpace("leadingComments")

  fun testLineCommentBeforeBracket() = doTest()

  fun testListValueSpacing() = doTest()

  fun testMemberPaths() = doTest()

  fun testMixins() = doTest()

  fun testNamedTypeInlineBreak() = doTest()

  fun testNamedTypeInlineBreakNoCommentSpace() = doTestWithoutCommentSpace("namedTypeInlineBreak")

  fun testNullableListRoundTrip() = doTest()

  fun testStructuralEmit() = doTest()

  fun testTaggedLiteral() = doTest()

  fun testTopLevelBlankCollapse() = doTest()

  fun testTrailingComments() = doTest()

  fun testTypeAnnotations() = doTest()

  fun testTypeAnnotationsElementNullable() = doTest()

  fun testTypesNamespacedConstructor() = doTest()

  fun testViewAndEnumMember() = doTest()

  private fun doTest() {
    val name = getTestName(true)
    doTest(name, "${name}_after.prisma")
  }

  private fun doTestWithoutCommentSpace(name: String) {
    val project = project
    CodeStyle.doWithTemporarySettings(project, CodeStyle.getSettings(project)) { settings ->
      settings.getCommonSettings(PrismaLanguage).LINE_COMMENT_ADD_SPACE_ON_REFORMAT = false
      doTest(name, "${name}_noCommentSpace_after.prisma")
    }
  }

  private fun doTest(name: String, expectedFile: String) {
    val file = myFixture.configureByFile("$name.prisma")
    WriteCommandAction.runWriteCommandAction(project) {
      CodeStyleManager.getInstance(project).reformat(file)
    }
    myFixture.checkResultByFile(expectedFile)
  }
}
