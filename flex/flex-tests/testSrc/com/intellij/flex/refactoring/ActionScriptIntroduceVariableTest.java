// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.openapi.project.Project;
import com.intellij.refactoring.util.CommonRefactoringUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.util.List;
import java.util.function.Function;

import static com.intellij.flex.refactoring.ActionScriptIntroduceVariableTestUtil.FIRST_EXPRESSION;
import static com.intellij.flex.refactoring.ActionScriptIntroduceVariableTestUtil.LAST_EXPRESSION;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@TestApplication
public class ActionScriptIntroduceVariableTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    codeInsightFixture.get().setTestDataPath(FlexTestUtils.getTestDataPath("refactoring/introduceVariable/"));
    testName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false);
  }

  private void doTest(@Nullable String name, boolean replaceAll, @NotNull Function<List<String>, String> expressionChooser) {
    ActionScriptIntroduceVariableTestUtil.doTest(codeInsightFixture.get(), testName, ".js2", name, replaceAll, expressionChooser);
  }

  private void ecmaTest() {
    doTest("created", true, LAST_EXPRESSION);
  }

  private void ecmaTestFails() {
    assertThrows(CommonRefactoringUtil.RefactoringErrorHintException.class, this::ecmaTest);
  }

  /**
   * Keeps the suggested name when {@code name} is null.
   */
  private void simpleTest(@Nullable String name) {
    doTest(name, false, LAST_EXPRESSION);
  }

  private void firstVariantEcmaCompletion() {
    doTest("xxx", false, FIRST_EXPRESSION);
  }

  @Test
  public void testIntroduceAddsType() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType2() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType3() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType4() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType5() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType6() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType7() {
    doTest("created", true, LAST_EXPRESSION);
  }

  @Test
  public void testIntroduceAddsType8() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType9() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10_2() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10_3() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10_4() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10_5() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10_6() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10_7() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10_8() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType10_9() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType11() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType11_2() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType12() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType12_2() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType12_3() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType12_4() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType12_5() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType12_6() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType12_7() {
    ecmaTest();
  }

  @Test
  public void testIntroduceAddsType12_8() {
    ecmaTest();
  }

  @Test
  public void testIntroduceStatic() {
    ecmaTest();
  }

  @Test
  public void testIntroduceStatic_2() {
    ecmaTest();
  }

  @Test
  public void testIntroduceOnClassLevel() {
    ecmaTest();
  }

  @Test
  public void testIntroduceForVoidExpr() {
    ecmaTestFails();
  }

  @Test
  public void testIntroduceForTypeRef() {
    ecmaTestFails();
  }

  @Test
  public void testIntroduceForTypeRef2() {
    ecmaTestFails();
  }

  @Test
  public void testIntroduceForTypeRef2_2() {
    ecmaTestFails();
  }

  @Test
  public void testIntroduceForVector() {
    simpleTest(null);
  }

  @Test
  public void testIntroduceForVector_2() {
    simpleTest("reverse");
  }

  @Test
  public void testIntroduceForVector_3() {
    simpleTest(null);
  }

  @Test
  public void testIntroduceForVector_4() {
    simpleTest(null);
  }

  @Test
  public void testIntroduceForVector_5() {
    simpleTest(null);
  }

  @Test
  public void testIntroduceForVector_6() {
    simpleTest(null);
  }

  @Test
  public void testIntroduceForVector_7() {
    simpleTest(null);
  }

  @Test
  public void testIntroduceForVector_8() {
    simpleTest(null);
  }

  @Test
  public void testIntroduceForActualParameter() {
    simpleTest(null);
  }

  @Test
  public void testSmartIntroduce_3() {
    ecmaTest();
  }

  @Test
  public void testSmartIntroduce_4() {
    ecmaTestFails();
  }

  @Test
  public void testSmartIntroduce_5() {
    firstVariantEcmaCompletion();
  }

  @Test
  public void testSmartIntroduce_6() {
    firstVariantEcmaCompletion();
  }

  @Test
  public void testSmartIntroduce_7() {
    firstVariantEcmaCompletion();
  }

  @Test
  public void testSmartIntroduce_8() {
    firstVariantEcmaCompletion();
  }

  @Test
  public void testSmartIntroduce_9() {
    firstVariantEcmaCompletion();
  }

  @Test
  public void testSmartIntroduce_10() {
    firstVariantEcmaCompletion();
  }

  @Test
  public void testSmartIntroduce2() {
    doTest("created", true, LAST_EXPRESSION);
  }

  @Test
  public void testAmbiguousType() {
    ecmaTest();
  }

  @Test
  public void testNoIntroduceForVectorLiteral() {
    ecmaTestFails();
  }

  @Test
  public void testIntroduceCall() {
    doTest("created", false, LAST_EXPRESSION);
  }

  @Test
  public void testIntroduceNamespace() {
    doTest("namespace", true, LAST_EXPRESSION);
  }

  @Test
  public void testIntroduceFunctionFromCall() {
    doTest("fun", true, LAST_EXPRESSION);
  }
  @Test
  public void testNewVectorOfVector() {
    simpleTest(null);
  }

  @Test
  public void testNewVectorOfVector2() {
    simpleTest(null);
  }

  @Test
  public void testDefinitionExprNotSuggested2() {
    doTest("created", false, options -> {
      assertEquals(List.of("obj", "obj.prp=2"), options);
      return options.get(0);
    });
  }

  @Test
  public void testIntroduceInElseIf() {
    simpleTest(null);
  }
}
