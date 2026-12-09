// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package com.intellij.coldFusion;

import com.intellij.codeInsight.editorActions.CodeBlockUtil;
import com.intellij.codeInsight.highlighting.BraceMatchingUtil;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.highlighter.EditorHighlighter;
import com.intellij.openapi.editor.highlighter.HighlighterIterator;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Created by Lera Nikolaenko
 */
@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/CFML/testData/matcher/")
public class CfmlMatcherTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String myTestName;
  public static final int BEGIN = 0;
  public static final int END = 1;
  public static final String PAIR_MARKER = "<pair>";

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false);
  }

  private void doTest() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final int pairOffset = configureByTestFile(myTestName);
    ReadAction.runBlocking(() -> {
      int offset = myFixture.getEditor().getCaretModel().getOffset();
      EditorHighlighter editorHighlighter = myFixture.getEditor().getHighlighter();
      HighlighterIterator iterator = editorHighlighter.createIterator(offset);
      boolean forward = offset < pairOffset;
      boolean matched = BraceMatchingUtil
        .matchBrace(myFixture.getEditor().getDocument().getCharsSequence(), myFixture.getFile().getFileType(), iterator, forward);

      assertTrue(matched);
      assertEquals(pairOffset, iterator.getStart());
    });
  }

  private int configureByTestFile(String testName) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(testName + ".cfml");

    String pairMarker = PAIR_MARKER;
    int pairOffset = ReadAction.computeBlocking(() -> myFixture.getFile().getText().indexOf(pairMarker));
    if (pairOffset == -1) {
      assertThat("File lacks pair marker").isNullOrEmpty();
    }

    Document document = myFixture.getEditor().getDocument();
    WriteCommandAction.runWriteCommandAction(myFixture.getProject(), () -> document.replaceString(pairOffset, pairOffset + pairMarker.length(), ""));
    EdtTestUtil.runInEdtAndWait(() -> PsiDocumentManager.getInstance(myFixture.getProject()).commitDocument(document));

    return pairOffset;
  }

  private void doTestGoingTo(int direction) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final int pairOffset = configureByTestFile(myTestName);
    EdtTestUtil.runInEdtAndWait(() -> {
      if (direction == BEGIN) {
        CodeBlockUtil.moveCaretToCodeBlockStart(myFixture.getProject(), myFixture.getEditor(), false);
      }
      else {
        CodeBlockUtil.moveCaretToCodeBlockEnd(myFixture.getProject(), myFixture.getEditor(), false);
      }
    });
    assertEquals(pairOffset, ReadAction.computeBlocking(() -> myFixture.getEditor().getCaretModel().getOffset()));
  }

  @Test
  public void testPairedTagsMatching() {
    doTest();
  }

  @Test
  public void testPairedSeparatedTagsMatching() {
    doTest();
  }

  @Test
  public void testPairedCurlyBracesMatching() {
    doTest();
  }

  @Test
  public void testPairedBracesMatchingInExpression() {
    doTest();
  }

  @Test
  public void testCfmoduleMatching() {
    doTest();
  }

  @Test
  public void testCfmoduleMatching2() {
    doTest();
  }

  @Test
  public void testGoToOpeningTag() {
    doTestGoingTo(BEGIN);
  }

  @Test
  public void testGoToClosingTag() {
    doTestGoingTo(END);
  }

  @Test
  public void testGoToOpeningCurlyBrace() {
    doTestGoingTo(BEGIN);
  }
}
