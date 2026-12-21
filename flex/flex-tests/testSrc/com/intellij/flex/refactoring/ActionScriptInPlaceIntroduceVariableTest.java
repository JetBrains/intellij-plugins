package com.intellij.flex.refactoring;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.flex.FlexModuleType;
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
public class ActionScriptInPlaceIntroduceVariableTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture(FlexModuleType.MODULE_TYPE_ID);
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.setTestDataPath(FlexTestUtils.getTestDataPath("refactoring/introduceVariable/"));
    testName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false);
    FlexTestUtils.allowFlexVfsRootsFor(myFixture.getTestRootDisposable(), "refactoring/introduceVariable/");
    FlexTestUtils.setupFlexSdk(myFixture.getModule(), testName, getClass(), myFixture.getTestRootDisposable());
  }

  private void doTest() {
    ActionScriptIntroduceVariableTestUtil.doTest(codeInsightFixture.get(), testName, ".as", "created", false, LAST_EXPRESSION);
  }

  @Test
  public void testInplaceBasicAS() {
    doTest();
  }

  @Test
  public void testInplaceSecondOccurrence() {
    doTest();
  }

  @Test
  public void testInplaceWithNamespace() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    String name1 = "test1/" + testName + "1";
    String name2 = "test2/" + testName + "2";
    EdtTestUtil.runInEdtAndWait(() -> myFixture.configureByFiles(name2 + ".as", name1 + ".as"));
    ActionScriptIntroduceVariableTestUtil.introduce(myFixture, null, false, LAST_EXPRESSION);
    EdtTestUtil.runInEdtAndWait(() -> myFixture.checkResultByFile(testName + "2_after.as"));
  }
}
