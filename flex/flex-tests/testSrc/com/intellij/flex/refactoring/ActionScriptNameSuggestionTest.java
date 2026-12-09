// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.names.JSNameSuggestionsUtil;
import com.intellij.lang.javascript.names.JSNamedEntityKind;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.ArrayUtil;
import com.intellij.util.ArrayUtilRt;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.util.Collections;
import java.util.List;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class ActionScriptNameSuggestionTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testMethodName;


  @BeforeEach
  void setUp(TestInfo testInfo) throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    myFixture.setTestDataPath(FlexTestUtils.getTestDataPath("/refactoring/introduce/nameSuggestion"));
  }

  @Test
  public void testIntroduceSuggestNiceNames() {
    String[] strings = getNamesForIntroduce("js2");
    assertTrue(strings != null && strings.length > 0);
    final String selectedName = "year2";
    assertTrue(ArrayUtil.indexOf(strings, selectedName) >= 0);
    assertTrue(ArrayUtil.indexOf(strings, "fullYear2") >= 0);
    assertTrue(ArrayUtil.indexOf(strings, "2") < 0);
  }

  @Test
  public void testIntroduceSuggestNiceNames2() {
    String[] strings = getNamesForIntroduce("js2");
    final String selectedName = "queryBuilder";
    assertTrue(ArrayUtil.indexOf(strings, selectedName) >= 0);
    assertTrue(ArrayUtil.indexOf(strings, "builder") >= 0);
    assertTrue(ArrayUtil.indexOf(strings, "simpleQueryBuilder") >= 0);
  }

  @Test
  public void testIntroduceSuggestNiceNames3() {
    assertEquals("listOfFunctions", ArrayUtil.getFirstElement(getNamesForIntroduce("js2")));
  }

  @Test
  public void testIntroduceSuggestNiceNames4() {
    assertEquals("xxx1", getNamesForIntroduce("js2")[1]);
  }

  @Test
  public void testIntroduceSuggestNiceNames4_2() {
    assertEquals("xxx", getNamesForIntroduce("js2")[1]);
  }

  @Test
  public void testIntroduceSuggestNiceNames5() {
    assertEquals("strings", getNamesForIntroduce("js2")[0]);
  }

  @Test
  public void testIntroduceSuggestNiceNames6() {
    assertEquals("xxx", getNamesForIntroduce("js2")[0]);
  }

  @Test
  public void testIntroduceSuggestNiceNames8() {
    assertEquals("bar", getNamesForIntroduce("js2")[0]);
  }

  @Test
  public void testIntroduceSuggestNiceNames8_2() {
    assertEquals("bar", getNamesForIntroduce("js2")[0]);
  }

  @Test
  public void testIntroduceSuggestNiceNames9() {
    String[] strings = getNamesForIntroduce("as");
    assertThat(strings).containsExactlyInAnyOrder("iosHandler", "handler", "url");
  }

  private String[] getNamesForIntroduce(String extension) {
    return getNamesForIntroduce(extension, "", JSNamedEntityKind.Variable);
  }

  private String @NotNull [] getNamesForIntroduce(String extension, String prefix, JSNamedEntityKind kind) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(PlatformTestUtil.getTestName(testMethodName, false) + "." + extension);
    return ReadAction.computeBlocking(() -> {
      JSExpression expression = getSelectedExpression();
      JSElement scope = getScope(expression);
      List<String> strings =
        JSNameSuggestionsUtil.generateVariableNamesFromExpression(expression, scope, prefix, Collections.emptyList(),
                                                                  kind);
      return ArrayUtilRt.toStringArray(strings);
    });
  }

  private static JSElement getScope(JSExpression expression) {
    return PsiTreeUtil.getParentOfType(expression, JSFunction.class, JSFile.class);
  }

  private @NotNull JSExpression getSelectedExpression() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    int selectionStart = myFixture.getEditor().getSelectionModel().getSelectionStart();
    int selectionEnd = myFixture.getEditor().getSelectionModel().getSelectionEnd();
    JSExpression expression = PsiTreeUtil.findElementOfClassAtRange(myFixture.getFile(), selectionStart, selectionEnd, JSExpression.class);
    assertNotNull(expression, String.format("Expected expression between selection markers at offsets %s and %s, but was null", selectionStart, selectionEnd));
    return expression;
  }
}
