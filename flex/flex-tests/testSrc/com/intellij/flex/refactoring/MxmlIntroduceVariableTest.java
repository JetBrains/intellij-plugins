// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.flex.refactoring.ActionScriptIntroduceVariableTestUtil.LAST_EXPRESSION;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;

@TestApplication
public class MxmlIntroduceVariableTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    codeInsightFixture.get().setTestDataPath(FlexTestUtils.getTestDataPath("refactoring/introduceVariable/"));
    testName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false);
  }

  private void doTest() {
    ActionScriptIntroduceVariableTestUtil.doTest(codeInsightFixture.get(), testName, ".mxml", "created", true, LAST_EXPRESSION);
  }

  @Test
  public void testKeepCData() {
    doTest();
  }

  /**
   * The handler does nothing in a binding: it shows no chooser and no error hint.
   */
  @Test
  public void testNoIntroduceInBinding() {
    CodeInsightTestFixture fixture = codeInsightFixture.get();
    EdtTestUtil.runInEdtAndWait(() -> fixture.configureByFile(testName + ".mxml"));
    ActionScriptIntroduceVariableTestUtil.introduce(fixture, "created", true, LAST_EXPRESSION);
    EdtTestUtil.runInEdtAndWait(() -> fixture.checkResultByFile(testName + ".mxml"));
  }
}
