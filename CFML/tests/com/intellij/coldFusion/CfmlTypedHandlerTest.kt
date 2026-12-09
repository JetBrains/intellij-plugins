package com.intellij.coldFusion

import com.intellij.openapi.application.EDT
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.propertyBased.CheckHighlighterConsistency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.annotations.NonNls
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo

@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/CFML/testData/typedHandler")
class CfmlTypedHandlerTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private val project: Project get() = myFixture.project
  private lateinit var testName: String

  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testName = PlatformTestUtil.getTestName(testInfo.testMethod.get().name, true)
  }

  @Test
  fun testSimpleTagGTCompletion(): Unit = doTest('>')

  @Test
  fun testSimpleTagGTCompletion2(): Unit = doTest('>')

  @Test
  fun testInnerTagGTCompletion(): Unit = doTest('>')

  @Test
  fun testOuterTagGTCompletion1(): Unit = doTest('>')

  @Test
  fun testOuterTagGTCompletion2(): Unit = doTest('>')

  @Test
  fun testSimpleTagGTNoCompletion(): Unit = doTest('>')

  @Test
  fun testInnerTagGTNoCompletion(): Unit = doTest('>')

  @Test
  fun testOuterTagGTNoCompletion1(): Unit = doTest('>')

  @Test
  fun testOuterTagGTNoCompletion2(): Unit = doTest('>')

  @Test
  fun testSeveralTagsGTCompletion(): Unit = doTest('>')

  @Test
  fun testInvokeClosingNotInsertion(): Unit = doTest('>')

  @Test
  fun testModuleClosingNotInsertion(): Unit = doTest('>')

  @Test
  fun testQuoteCompletion(): Unit = doTest('\"')

  @Test
  fun testQuoteDeletion(): Unit = doTest('\b')

  @Test
  fun testEnterHandler(): Unit = doTest('\n')

  @Test
  fun testNpeEnterHandler(): Unit = doTest('\n')

  @Test
  fun testEnterHandlerInsideCfFunction(): Unit = doTest('\n')

  @Test
  fun testEnterHandlerAfterTemplateText(): Unit = doTest('\n')

  @Test
  fun testEnterHandlerInsideHtmlBlock(): Unit = doTest('\n')

  // public void testLiveTemplate() throws Throwable { doTest('\t'); }

  // IDEA-148357, until we calculate properly where we should insert double pounds
  @Test
  fun testSharpCompletion(): Unit = doTest('#')

  @Test
  fun testInnerSharpCompletion(): Unit = doTest('#')

  @Test
  fun testRightBracketInQuotes(): Unit = doTest(')')

  @Test
  fun testNoInsertionRCurlyBracketIfIncorrect(): Unit = doTest('\n')

  @Test
  fun testEditing(): Unit = timeoutRunBlocking {
    @NonNls val s1 = "<table bgcolor=\"#FFFFFF\"><cfoutput>\n" + "  <div id=\"#bColumn2"
    val s2 = "\" />\n" + "</cfoutput></table>"
    val s = s1 + s2

    myFixture.configureByText("a.cfml", s)
    WriteCommandAction.runWriteCommandAction(project) {
      myFixture.editor.document.insertString(s1.length, "#")
    }
    withContext(Dispatchers.EDT) {
      CheckHighlighterConsistency.performCheck(myFixture.editor)
    }
  }

  @Test
  fun testRightBracketInsertion(): Unit = doTest('(')

  @Test
  fun testRightSquareBracketInsertion(): Unit = doTest('[')

  @Test
  fun testRightCurlyBracketInsertion(): Unit = doTest('{')

  @Test
  fun testLeftBracketDeletion(): Unit  = doTest('\b')

  @Test
  fun testLeftSquareBracketDeletion(): Unit = doTest('\b')

  @Test
  fun testLeftCurlyBracketDeletion(): Unit = doTest('\b')

  /**
   * IDEA-179998 it is a regression test to reproduce wrong auto-closing tag for mixed CFML and HTML file
   */
  @Test
  fun testHtmlMixedCloseTag(): Unit = doTest('/')

  @Test
  fun testHtmlMixedCloseTag2(): Unit = doTest('/')

  @Test
  fun testHtmlMixedCloseTag3(): Unit = doTest('/')

  //IDEA-205201
  @Test
  fun testHtmlMixedCloseTag4(): Unit = doTest('/')

  //IDEA-205201
  @Test
  fun testHtmlMixedCloseTag5(): Unit = doTest('/')

  @Test
  fun testPureCfmlCloseTag(): Unit = doTest('/')

  @Test
  fun testCfmlComplexCloseTag(): Unit = doTest('/') // IDEA-205139 regression test


  private fun doTest(typed: Char) {
    myFixture.configureByFile(Util.getInputDataFileName(testName))
    myFixture.type(typed)
    myFixture.checkResultByFile(Util.getExpectedDataFileName(testName))
  }

}
