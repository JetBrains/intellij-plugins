// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.highlighting;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.ide.highlighter.HighlighterFactory;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.openapi.editor.highlighter.EditorHighlighter;
import com.intellij.openapi.editor.highlighter.HighlighterIterator;
import com.intellij.openapi.project.Project;
import com.intellij.psi.StringEscapesTokenTypes;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
public class ActionScriptEditorHighlighterTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);

  @BeforeEach
  void setUp() {
    codeInsightFixture.get().setTestDataPath(getTestDataPath());
  }


  private @NotNull String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("lexer/");
  }

  @Test
  public void testEditorHighlighting() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile("1.js2");
    EditorHighlighter highlighter = HighlighterFactory.createHighlighter(myFixture.getProject(), myFixture.getFile().getVirtualFile());
    highlighter.setText(myFixture.getEditor().getDocument().getText());
    HighlighterIterator iterator = highlighter.createIterator(0);
    assertEquals(JSTokenTypes.PACKAGE_KEYWORD, iterator.getTokenType());

    //                10        20
    //      01 2345 6789 01 234567890
    String text = "'\\xFF\\111\\v\\0'";
    highlighter.setText(text);
    iterator = highlighter.createIterator(3);
    assertEquals(StringEscapesTokenTypes.VALID_STRING_ESCAPE_TOKEN, iterator.getTokenType());
    iterator = highlighter.createIterator(6);
    assertEquals(StringEscapesTokenTypes.INVALID_CHARACTER_ESCAPE_TOKEN, iterator.getTokenType());
    iterator = highlighter.createIterator(10);
    assertEquals(StringEscapesTokenTypes.INVALID_CHARACTER_ESCAPE_TOKEN, iterator.getTokenType());
    iterator = highlighter.createIterator(11);
    assertEquals(StringEscapesTokenTypes.INVALID_CHARACTER_ESCAPE_TOKEN, iterator.getTokenType());

    //                10        20
    //      012345678901234567890
    text = "str.replace(/[/][*]/g,\"txt\");";
    highlighter.setText(text);
    iterator = highlighter.createIterator(15);
    assertEquals(JSTokenTypes.REGEXP_LITERAL, iterator.getTokenType());

    text = " ";
    highlighter.setText(text);
    iterator = highlighter.createIterator(0);
    assertEquals(JSTokenTypes.WHITE_SPACE, iterator.getTokenType());
  }
}
