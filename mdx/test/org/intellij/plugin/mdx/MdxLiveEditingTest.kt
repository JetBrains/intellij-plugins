package org.intellij.plugin.mdx

import com.intellij.application.options.CodeStyle
import com.intellij.codeInsight.CodeInsightSettings
import com.intellij.codeInsight.editorActions.CompletionAutoPopupHandler
import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.openapi.application.impl.NonBlockingReadActionImpl
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.highlighter.HighlighterIterator
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.impl.DebugUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.TestModeFlags
import com.intellij.testFramework.assertNoErrorLogged
import org.intellij.plugin.mdx.completion.MdxXmlAutoPopupEnabler
import org.intellij.plugin.mdx.js.MdxJSLanguage
import org.intellij.plugin.mdx.lang.MdxLanguage
import org.junit.jupiter.api.Test

/**
 * LIVE editor feature tests for MDX:
 *  - JSX tag-name auto-popup on typing `<` (and extending a `<My` prefix);
 *  - auto-closing JSX/HTML tags (and the `<>` fragment) on typing `>`.
 *
 * Both features bridge the typed-handler dispatch (which sees the base Markdown/MDX file) to the JSX
 * PSI living in the projected MdxJS layer. WEB-78468.
 */
@TestDataPath($$"$PROJECT_ROOT/contrib/mdx/testData/liveEditing")
class MdxLiveEditingTest : MdxTestBase() {

  // -------------------------------------------------------------------------
  // FEATURE 1: JSX tag-name auto-popup on `<`
  //
  // The autopopup is scheduled by the platform XmlAutoPopupHandler only when an XmlAutoPopupEnabler
  // approves the context. The two layers are tested separately: MdxXmlAutoPopupEnabler gating
  // directly (deterministic), plus end-to-end lookup contents through the async autopopup and the
  // synchronous completion.
  // -------------------------------------------------------------------------

  private fun typeAndPumpAutoPopup(ch: Char) {
    TestModeFlags.set(CompletionAutoPopupHandler.ourTestingAutopopup, true, testRootDisposable)
    myFixture.type(ch)
    // The autopopup is scheduled on the keystroke and runs asynchronously (CommittingDocuments ->
    // non-blocking read action -> show-lookup on the EDT). Cycle event-pumping and NBRA-draining
    // until the lookup appears.
    repeat(10) {
      PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue()
      NonBlockingReadActionImpl.waitForAsyncTaskCompletion()
      PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue()
      if (myFixture.lookup != null) return
    }
  }

  /** Mirror the platform contract: the enabler is consulted on committed PSI. */
  private fun enablerApproves(): Boolean {
    PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()
    return MdxXmlAutoPopupEnabler().shouldShowPopup(myFixture.file, myFixture.caretOffset)
  }

  private fun assertEnablerApproves(typeKeys: String) {
    myFixture.configureByText("test.mdx", "<caret>")
    myFixture.type(typeKeys)
    assertTrue(enablerApproves())
  }

  private fun assertEnablerRejects(typeKeys: String = "") {
    myFixture.configureByFile("$testName.mdx")
    if (typeKeys.isNotEmpty()) myFixture.type(typeKeys)
    assertFalse(enablerApproves())
  }

  private fun checkTyping(completionChar: Char) {
    myFixture.configureByFile("$testName.mdx")
    myFixture.type(completionChar.toString())
    myFixture.checkResultByFile("${testName}_after.mdx")
  }

  private fun checkAutoWrapOnTyping(text: String) {
    CodeStyle.doWithTemporarySettings(myFixture.project, CodeStyle.getSettings(myFixture.project)) { settings ->
      settings.WRAP_WHEN_TYPING_REACHES_RIGHT_MARGIN = true
      settings.getCommonSettings(MdxLanguage).RIGHT_MARGIN = 80
      myFixture.configureByFile("$testName.mdx")
      myFixture.type(text)
      myFixture.checkResultByFile("${testName}_after.mdx")
    }
  }

  @Test
  fun testEnablerApprovesLessThan() {
    assertEnablerApproves("<")
  }

  @Test
  fun testEnablerApprovesTagNamePrefix() {
    assertEnablerApproves("<My")
  }

  @Test
  fun testEnablerRejectsInsideFencedCodeBlock() {
    assertEnablerRejects("<")
  }

  @Test
  fun testEnablerRejectsInsideFrontMatter() {
    assertEnablerRejects("<")
  }

  @Test
  fun testEnablerRejectsNonTagContext() {
    // No '<' before the caret: not a tag-start context.
    assertEnablerRejects()
  }

  @Test
  fun testTagNameAutoPopupFiresInJsxContext() {
    // End-to-end: typing a JSX tag-name character in a `<…` context makes the enabler-gated
    // XmlAutoPopupHandler schedule the completion auto-popup (a lookup appears). The *contents* of
    // that lookup are asserted deterministically by testTagNameCompletionAtUnbalancedPrefix, because
    // driving the async completion to completion from this @RunInEdt fixture is not reliable.
    myFixture.configureByFile("MyComponent.mdx")
    myFixture.configureByFile("$testName.mdx")
    typeAndPumpAutoPopup('y')
    assertNotNull("Expected an auto-popup lookup after typing a JSX tag-name character", myFixture.lookup)
  }

  // -------------------------------------------------------------------------
  // FEATURE 2: auto-close JSX/HTML tags on `>`
  // -------------------------------------------------------------------------

  @Test
  fun testAutoCloseHtmlTag() = checkTyping('>')

  @Test
  fun testAutoCloseCustomComponentTag() = checkTyping('>')

  @Test
  fun testAutoCloseFragment() = checkTyping('>')

  @Test
  fun testAutoCloseFragmentNestedInTag() = checkTyping('>')

  @Test
  fun testAutoCloseFragmentNestedInBraces() = checkTyping('>')

  @Test
  fun testAutoCloseDoesNotAbsorbAdjacentTrailingText() {
    // The tag-name scan must stop at the caret, not absorb adjacent trailing text with no separator.
    checkTyping('>')
  }

  /**
   * Completing the innermost of several same-named nested tags (`<a>` six levels deep under a
   * differently-named `<data>`) must not crash: the auto-close feature's own `</a>` insertion, landing
   * mid-keystroke before the typed `>` completes the tag, used to let
   * [org.intellij.plugin.mdx.lang.parse.MdxJsxScanner.scanJsxElement]'s tag-matching stack reach past
   * the still-open `<data>` and pop it along with the outer `<a>`, producing two overlapping
   * MDX_JSX_FLOW_ELEMENT ranges and throwing "Intersecting parsed nodes detected" from the incremental
   * lexer. WEB-78468.
   */
  @Test
  fun testAutoCloseInDeeplyNestedSameNameTags() = checkTyping('>')

  @Test
  fun testAutoCloseInDeepMixedNameTagsConvergesToFreshParse() {
    myFixture.configureByFile("${testName}_after.mdx")
    val fresh = nestedJsxSignature()

    myFixture.configureByFile("$testName.mdx")
    assertNoErrorLogged { myFixture.type(">") }

    myFixture.checkResultByFile("${testName}_after.mdx")
    assertEquals("Typing the inner tag must converge to the fresh parse", fresh, nestedJsxSignature())
  }

  @Test
  fun testRenamingMultilineOpeningTagKeepsMdxJsPsi() {
    myFixture.configureByFile("$testName.mdx")
    WriteCommandAction.runWriteCommandAction(myFixture.project) {
      myFixture.editor.document.replaceString(1, 4, "dix")
    }
    PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()

    val tagNames = nodesOfTypeAllRoots(XML_TAG_NAME).map { it.text }
    assertTrue("Transiently mismatched tags must remain in MdxJS PSI: $tagNames", tagNames.containsAll(listOf("dix", "div")))
  }

  @Test
  fun testWrappedParagraphEditsConvergeToFreshParse() {
    fun psiSignature(): List<String> {
      PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()
      return allRoots().map { DebugUtil.psiToString(it, false) }
    }

    val text = "<div>\n    <p>this\n        is\n        broken</p>\n</div>"
    myFixture.configureByText("wrapped.mdx", text)
    val fresh = psiSignature()
    assertEquals(2, allRoots().size)
    assertEquals(2, nodesOfType(myFixture.file, "MDX_JSX_FLOW_ELEMENT").size)
    assertEquals(4, nodesOfTypeAllRoots(XML_TAG_NAME).size)
    assertEquals(listOf("this\n        is\n        broken"), nodesOfType(myFixture.file, "PARAGRAPH").map { it.text })
    assertNoPsiErrors()

    val document = myFixture.editor.document
    for (end in text.indices.reversed()) {
      WriteCommandAction.runWriteCommandAction(myFixture.project) { document.deleteString(end, end + 1) }
      psiSignature()
    }
    for (character in text) {
      WriteCommandAction.runWriteCommandAction(myFixture.project) { document.insertString(document.textLength, character.toString()) }
      psiSignature()
    }
    assertEquals(fresh, psiSignature())
    assertEquals(listOf("this\n        is\n        broken"), nodesOfType(myFixture.file, "PARAGRAPH").map { it.text })
    assertNoPsiErrors()
  }

  @Test
  fun testNestedJsxStructureAndHighlightingDoNotDependOnEditOrder() {
    myFixture.configureByFile("$testName.mdx")
    val fresh = nestedJsxSignature()
    assertEquals("The final text must have both base JSX flow elements", 2, fresh.count { it.startsWith("base:") })
    assertEquals("The final text must project four opening/closing tag names", 4, fresh.count { it.startsWith("tag:") })

    myFixture.configureByFile("${testName}_withoutList.mdx")
    WriteCommandAction.runWriteCommandAction(myFixture.project) {
      val document = myFixture.editor.document
      document.insertString(document.text.indexOf("  </div>"), "    - \n")
    }
    assertEquals("Adding the Markdown block last must converge to the fresh parse", fresh, nestedJsxSignature())

    myFixture.configureByFile("${testName}_listOnly.mdx")
    WriteCommandAction.runWriteCommandAction(myFixture.project) {
      val document = myFixture.editor.document
      document.insertString(document.textLength, "  </div>\n</div>\n")
      document.insertString(0, "<div>\n  <div>\n")
    }
    assertEquals("Wrapping the Markdown block last must converge to the fresh parse", fresh, nestedJsxSignature())
  }

  @Test
  fun testLargeDocumentCommitsAfterAnEarlyEdit() {
    val source = buildString {
      append("export const values = [\n")
      repeat(10_000) { index ->
        append("  'value-")
        append(index)
        append("',\n")
      }
      append("]\n\n<Box>content</Box>\n")
    }
    myFixture.configureByText("large.mdx", source)
    val document = myFixture.editor.document
    val valueStart = document.text.indexOf("value-0")

    WriteCommandAction.runWriteCommandAction(myFixture.project) {
      document.replaceString(valueStart, valueStart + "value-0".length, "updated-value")
    }
    PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()

    assertEquals(document.text, myFixture.file.text)
    assertTrue(myFixture.file.viewProvider.getPsi(MdxJSLanguage.INSTANCE)?.text?.contains("updated-value") == true)
  }

  @Test
  fun testTypingUnclosedFenceInsideJsxKeepsOuterHighlighting() {
    myFixture.configureByFile("${testName}_after.mdx")
    val finalText = myFixture.editor.document.text
    val fresh = nestedJsxSignature()
    val freshHighlights = fresh.filter { it.startsWith("highlight:") }
    assertEquals("Both outer tag names must remain highlighted", 2, freshHighlights.size)
    assertTrue(
      "Both outer tag names must retain JSX tag-name colors: $freshHighlights",
      freshHighlights.all { it.contains("XML_TAG_NAME") },
    )

    myFixture.configureByFile("$testName.mdx")
    // Each typed backtick is auto-closed, so the third keystroke leaves one unclosed six-character fence.
    myFixture.type("```")
    assertEquals(finalText, myFixture.editor.document.text)
    assertEquals("Typing the fence last must converge to the fresh parse", fresh, nestedJsxSignature())
  }

  private fun nestedJsxSignature(): List<String> {
    PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()
    val signature = mutableListOf<String>()
    signature.addAll(
      nodesOfType(myFixture.file, "MDX_JSX_FLOW_ELEMENT")
        .filter { it.firstChild != null }
        .map { "base:${it.textRange}" }
        .sorted(),
    )
    signature.addAll(
      nodesOfTypeAllRoots(XML_TAG_NAME)
        .map { "tag:${it.text}@${it.textRange}" }
        .sorted(),
    )

    val tagRanges = nodesOfTypeAllRoots(XML_TAG_NAME).map { it.textRange.startOffset to it.textRange.endOffset }.toSet()
    val iterator: HighlighterIterator = myFixture.editor.highlighter.createIterator(0)
    while (!iterator.atEnd()) {
      if (iterator.start to iterator.end in tagRanges) {
        signature.add("highlight:${iterator.start}:${iterator.textAttributesKeys.map { it.externalName }}")
      }
      iterator.advance()
    }
    return signature
  }

  @Test
  fun testExpressionSuffixEditsConvergeToTheFreshParse() {
    val source = "{1}<div>\nbody\n</div><p/>\n\n## Heading"
    myFixture.configureByText("boundary.mdx", source)
    val fresh = nestedJsxSignature()

    for (suffix in listOf(" text", "{2}", " ")) {
      WriteCommandAction.runWriteCommandAction(myFixture.project) {
        myFixture.editor.document.insertString(3, suffix)
      }
      PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()
      WriteCommandAction.runWriteCommandAction(myFixture.project) {
        myFixture.editor.document.deleteString(3, 3 + suffix.length)
      }

      assertEquals(fresh, nestedJsxSignature())
      assertHasMarkdownHeading("Heading", 2)
      assertNoPsiErrors()
    }
  }

  @Test
  fun testNoAutoCloseInsideArrowFunctionExpression() {
    // Regression (WEB-78468): typing `>` to complete an `=>` arrow inside a `{…}` attribute expression
    // must NOT be treated as the tag terminator, so no spurious closing tag is inserted -- even when a
    // real closing tag already follows.
    checkTyping('>')
  }

  @Test
  fun testNoAutoCloseBuildingArrowInUnterminatedExpression() {
    // The attribute expression is still open (no `}` yet): a `>` continuing the arrow stays inside it.
    checkTyping('>')
  }

  @Test
  fun testNoAutoCloseForComparisonInsideExpression() {
    // A `>` comparison operator inside an attribute expression is likewise not a tag terminator.
    checkTyping('>')
  }

  @Test
  fun testNoAutoCloseInsideQuotedAttributeValue() {
    // A `>` inside a quoted attribute value is string text, not the tag terminator.
    checkTyping('>')
  }

  @Test
  fun testAutoCloseAfterCompletedAttributeExpression() {
    // Sanity: once the attribute expression is balanced and the caret is back at the tag's top level,
    // typing `>` still auto-closes the tag.
    checkTyping('>')
  }

  @Test
  fun testAutoCloseAfterMultilineAttributeExpression() {
    // The backward search for the opening `<` must skip a whole multi-line `{…}` expression, not abort
    // on its newlines or its `=>` arrow's `>`.
    checkTyping('>')
  }

  @Test
  fun testAutoCloseAfterMultilineAttributeExpressionWithTrailingSpace() {
    // Same as above but with trailing whitespace after `}}` before the caret: still one `</div>`.
    checkTyping('>')
  }

  // Void HTML elements (<br>/<img>/<input>/<hr>, ...) have no closing tag, so typing `>` after one
  // must insert nothing but the `>` itself.

  @Test
  fun testNoAutoCloseVoidBrTag() = checkTyping('>')

  @Test
  fun testNoAutoCloseVoidInputTag() = checkTyping('>')

  @Test
  fun testAutoCloseCapitalizedComponentNamedLikeVoidTag() {
    // Guard for the fix: the void-element check must be case-sensitive to lowercase names, so a
    // capitalized JSX component (never a void element) such as <Input> still auto-closes.
    checkTyping('>')
  }

  // --- Markdown hard wrapping ---------------------------------------------------------------

  @Test
  fun testAutoWrapLongMarkdownLine() = checkAutoWrapOnTyping("synchronization")

  @Test
  fun testAutoWrapKeepsMultiParagraphBlockQuote() = checkAutoWrapOnTyping("synchronization")

  @Test
  fun testAutoWrapDoesNotBreakInlineLink() = checkAutoWrapOnTyping("X")

  // --- Brace typing in JSX body (MdxBraceTypedHandler) ------------------------------------

  @Test
  fun testTypeExpressionBraceInsideJsxBody() = checkTyping('{')

  @Test
  fun testTypeInsideIndentedCodeFenceInJsxBody() = checkTyping('x')

  // --- Brace pairing beyond the JSX body: pinning tests for the brace-matcher redesign -----------
  // (.air/plans/mdx-brace-matcher-redesign.plan.md, WEB-78468). Outside a JSX body, braces now
  // auto-close and pair-delete through the platform's generic brace-matching mechanism. See
  // MdxInlineHighlightingLexer and MdxHighlightingLexerBase for the optimistic unterminated-brace
  // lexing that makes this possible. MdxBraceTypedHandler still exists. It still supplies the
  // JSX-body case. Deleting it today regresses testTypeExpressionBraceInsideJsxBody.
  // See the plan's Task 5 for that open item.

  /**
   * Pins the desired outcome for the user's prose example (WEB-78468).
   * Typing `{` between two prose words auto-closes to `{}`, like any other bracket.
   * See .air/plans/mdx-brace-matcher-redesign.plan.md.
   */
  @Test
  fun testAutoCloseBraceBetweenMarkdownWords() = checkTyping('{')

  /**
   * Backspace on a balanced `{}` pair flanked by prose removes both braces (WEB-78468).
   *
   * Section 2.4 of the plan traces the root cause of the earlier failure. The platform's
   * `BackspaceHandler` deletes the opener first. It then looks up the highlighter at that same
   * offset, to decide whether to also delete the closer. With no preceding `{` left to claim it,
   * the surviving `}` instantly reverted to plain Markdown text. The platform then found no brace
   * matcher for it, and stopped after removing only the opener.
   *
   * The fix collapses an orphaned `}` into JS content too, in MdxInlineHighlightingLexer. This
   * mirrors how a real JS lexer always tokenizes `}` as a real brace, matched or not.
   */
  @Test
  fun testBackspaceRemovesEmptyBracePairBetweenMarkdownWords() = checkTyping('\b')

  /**
   * This test confirms Task 3 of .air/plans/mdx-brace-matcher-redesign.plan.md.
   * A flow-level `{` should still get an eager finalize mid-document, not only at end-of-file.
   * Typing `{` at the start of a line already auto-closes to `{}` today.
   * This holds even with a further line of MDX content below it, not at end-of-file.
   */
  @Test
  fun testAutoCloseBraceInMidDocumentFlowExpression() = checkTyping('{')

  /**
   * This test confirms Task 2 step 4 of .air/plans/mdx-brace-matcher-redesign.plan.md.
   * That task treats a JSX attribute value as a separate follow-up.
   * Typing `{` in an attribute value already auto-closes to `{}` today.
   * This works through a path independent of MdxBraceTypedHandler's JSX-body-only guard.
   * This test guards that existing behavior against regression.
   */
  @Test
  fun testAutoCloseBraceInJsxAttributeValue() = checkTyping('{')

  /** Typing `{` in an empty file must auto-close to `{}`, like the user's example 2 (WEB-78468). */
  @Test
  fun testAutoCloseBraceInEmptyFile() = checkTyping('{')

  /** Typing `{` right after a trailing space at end-of-line must still auto-close to `{}`. */
  @Test
  fun testAutoCloseBraceAfterMarkdownText() = checkTyping('{')

  /**
   * Pins the Option-B outcome from .air/plans/mdx-brace-matcher-redesign.plan.md, section 2.3.
   * Typing `{` right against a following character, with no separator, must insert only the opener.
   * This matches `JSBraceMatcher.isPairedBracesAllowedBeforeType`: a real `.js` file does not
   * auto-close `{` glued directly onto an identifier either. Do not change this to the permissive
   * `prefix{<caret>}suffix` outcome; that outcome is deliberately rejected.
   */
  @Test
  fun testAutoCloseBraceInMiddleOfMarkdownText() = checkTyping('{')

  /** Typing `{` right before an existing `}` must not insert a second closer. */
  @Test
  fun testNoDuplicateCloseBraceBeforeExistingCloser() = checkTyping('{')

  /** Backspace on a bare, unflanked empty `{}` pair must remove both braces in one keystroke. */
  @Test
  fun testBackspaceRemovesEmptyBracePair() = checkTyping('\b')

  /** Typing `{` right inside an existing empty `{}` pair must nest a new pair inside it. */
  @Test
  fun testAutoCloseNestsInsideExistingEmptyPair() = checkTyping('{')

  /** With pair insertion off, typing `{` must insert only the opener, everywhere in MDX. */
  @Test
  fun testNoAutoCloseBraceWhenPairInsertionDisabled() {
    CodeInsightSettings.runWithTemporarySettings<Unit, Throwable> { settings ->
      settings.AUTOINSERT_PAIR_BRACKET = false
      checkTyping('{')
    }
  }

  /**
   * As [testNoAutoCloseBraceWhenPairInsertionDisabled], but inside a JSX element body (WEB-78468).
   * `MdxBraceTypedHandler` is the sole source of auto-close in this context. An earlier version of
   * the handler did not read this setting, so it kept inserting `}` even while the setting was off.
   */
  @Test
  fun testNoAutoCloseBraceWhenPairInsertionDisabledInJsxBody() {
    CodeInsightSettings.runWithTemporarySettings<Unit, Throwable> { settings ->
      settings.AUTOINSERT_PAIR_BRACKET = false
      checkTyping('{')
    }
  }

  /** With pair insertion off, Backspace on an empty `{}` pair must delete only the opener. */
  @Test
  fun testNoPairedBackspaceWhenPairInsertionDisabled() {
    CodeInsightSettings.runWithTemporarySettings<Unit, Throwable> { settings ->
      settings.AUTOINSERT_PAIR_BRACKET = false
      checkTyping('\b')
    }
  }

  // --- Formatter must not crash on transient/incomplete PSI (MdxFormattingModelBuilder) ----------

  @Test
  fun testBackspaceInIncompleteArrowFunctionDoesNotCrashFormatter() {
    myFixture.configureByFile("$testName.mdx")
    // The same platform call SmartIndentingBackspaceHandler makes via CodeStyle.getLineIndent.
    CodeStyleManager.getInstance(myFixture.project).getLineIndent(myFixture.file, myFixture.caretOffset)
  }

  @Test
  fun testLineIndentAfterUnclosedFenceFollowingEmptyFenceDoesNotCrashFormatter() {
    myFixture.configureByFile("$testName.mdx")
    CodeStyleManager.getInstance(myFixture.project).getLineIndent(myFixture.file, myFixture.caretOffset)
  }

  @Test
  fun testDoKeywordCompletionInsideFenceDoesNotCrashFormatter() {
    myFixture.configureByFile("$testName.mdx")
    TemplateManagerImpl.setTemplateTesting(testRootDisposable)
    assertNoErrorLogged { selectCompletionItem("do") }
    assertTrue(
      "Expected the fence content to survive the live-template reformat",
      myFixture.editor.document.text.contains("npx")
    )
  }


  // --- Backtick typing: auto-close and the fence language popup ------------------------------

  @Test
  fun testAutoCloseBacktick() = checkTyping('`')

  @Test
  fun testNoAutoCloseBacktickAfterWord() = checkTyping('`')

  /**
   * MarkdownQuoteHandler treats a lone backtick as an opener whenever it's not flanked by word
   * characters (IJPL-232322), which includes JSX bracket punctuation like `<`/`>` - so a backtick typed
   * between JSX tags auto-closes the same as it would between other punctuation or whitespace.
   */
  @Test
  fun testAutoCloseBacktickInsideJsxText() = checkTyping('`')

  /**
   * Typing the third backtick of a fence must offer the language list, the way it does in plain Markdown.
   * `MarkdownTypedHandler.checkAutoPopup` is what schedules that popup, and it used to bail on anything that is not
   * a `MarkdownFile` — so in .mdx no handler reacted to the backtick at all and no lookup ever appeared. The lookup
   * *contents* are asserted by MdxCompletionTest.testCodeFenceLanguageCompletionBetweenAdjacentDelimiters.
   */
  @Test
  fun testFenceLanguageAutoPopupFiresOnThirdBacktick() {
    // Typed from scratch, so each backtick auto-closes and the third leaves the caret amid six of them.
    myFixture.configureByText("test.mdx", "<caret>")
    myFixture.type("``")
    typeAndPumpAutoPopup('`')
    assertEquals("``````", myFixture.editor.document.text)
    assertNotNull("Expected an auto-popup lookup after typing the third backtick of a code fence", myFixture.lookup)
  }

  // --- Enter auto-indent inside JSX flow elements and code fences (MdxEnterHandler) -------------

  /**
   * Pressing Enter between braces inside an indented code fence expands the block: a body line one indent
   * step deeper than the opening line, then the closer on its own line (MdxEnterHandler). It must
   * also not corrupt the incremental lexer: the fence body is indented to +4 under `<div>`, and the pre-fix
   * fence scan (≤3-space rule) failed to skip it on the re-lex triggered by the edit,
   * scanning `{`/`}` as JSX and throwing "Intersecting parsed nodes". After the scanner fix the host stays
   * well-formed. The caret lands in the injected TS fragment, so the host is read via the top-level file. WEB-78468.
   */
  @Test
  fun testEnterBetweenBracesInCodeFenceInsideJsxDoesNotCorruptLexer() = checkTyping('\n')

  @Test
  fun testEnterInsideJavaScriptFenceNestedUnderTwoJsxElementsKeepsInjectionValid() {
    assertNoErrorLogged { checkTyping('\n') }
  }

  /**
   * Enter between a JSX element's tags inside an indented fence expands it like braces: a body line one step
   * deeper, the closing tag on its own line at the fence base (MdxEnterHandler runs before a
   * competing JS/XML delegate that would mis-indent it on the injected 0-based fragment).
   */
  @Test
  fun testEnterBetweenJsxTagsInCodeFenceInsideJsxIsIndented() = checkTyping('\n')

  /** As above for a component tag (`<Foo></Foo>`). */
  @Test
  fun testEnterBetweenComponentTagsInCodeFenceInsideJsxIsIndented() = checkTyping('\n')

  /** Enter right after a lone opening tag (no matching closer) keeps the new line at the tag's own indent. */
  @Test
  fun testEnterAfterOpeningJsxTagInCodeFenceInsideJsxIsIndented() = checkTyping('\n')

  /**
   * Enter between an empty JSX tag pair nested inside an ESM statement's function/expression body (e.g.
   * `export function f() { return <div></div> }`) indents the body line one step and keeps the closing tag
   * at the statement's own indent: MdxFormattingModelBuilder deliberately treats the whole MDX_ESM_BLOCK as
   * one opaque leaf (to leave import/export syntax untouched), so it has no structural indent info here and
   * the platform's default Enter handling would otherwise drop the closing tag to column 0. WEB-78468.
   */
  @Test
  fun testEnterBetweenJsxTagsInEsmBlockIsIndented() = checkTyping('\n')

  @Test
  fun testEnterBetweenJsxTagsAfterLeadingBlankLineIsIndented() = checkTyping('\n')

  /**
   * Enter below a whitespace-only line of an indented fence must leave that line alone. The sandbox round trip
   * used to dedent it to nothing and re-indent it back as an *empty* line, so writing the body back changed text
   * above the caret; that host change spans whole CODE_FENCE_CONTENT lines and invalidates the shreds of the
   * injected DocumentWindow the caret lives in, collapsing its length below the offset `EnterHandler` snapshotted
   * before calling the delegate ("Wrong caret offset change by MdxEnterHandler"). Both fixtures hinge on
   * lines that are *only* whitespace — keep them intact. WEB-78468.
   */
  @Test
  fun testEnterBelowIndentedBlankLineInInjectedFenceKeepsInjectionValid() = checkTyping('\n')

  /**
   * As above, but the caret sits *on* a whitespace-only line indented less than the fence base. Re-indenting that
   * line to the base on write-back replaced it whole, which desynced the injected document from its PSI
   * ("After patch: doc: ... ---PSI: ...") — the same corruption, caught one step earlier. The line keeps its own
   * whitespace; only the line Enter opens gets the fence base. WEB-78468.
   */
  @Test
  fun testEnterOnUnderIndentedBlankLineInInjectedFenceKeepsInjectionValid() = checkTyping('\n')

  /**
   * Splitting an existing text line inside a JSX flow element's body with Enter must keep the moved half
   * at the body's indent level, aligned with the sibling text line above it — not indent it one level
   * deeper: the platform's default Enter routes the split through the XML/JS formatter, which over-indents
   * once any other reformat has already run earlier in the session (MdxEnterHandler inserts the
   * line itself to avoid that path entirely). WEB-78468.
   */
  @Test
  fun testEnterSplittingTextInJsxFlowElementBodyKeepsSiblingIndent() = checkTyping('\n')

  /**
   * As [testEnterSplittingTextInJsxFlowElementBodyKeepsSiblingIndent], but the caret sits right after a space
   * rather than directly between two non-space characters: the JS/JSX parser splits JSX text into separate
   * `XmlText` siblings around embedded whitespace, so a caret right against that whitespace isn't strictly
   * inside either sibling — a case the original guard missed entirely. WEB-78468.
   */
  @Test
  fun testEnterAfterSpaceInJsxFlowElementBodyKeepsSiblingIndent() = checkTyping('\n')

}
