// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.ide.DataManager;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.refactoring.safeDelete.SafeDeleteHandler;
import com.intellij.refactoring.safeDelete.SafeDeleteProcessor;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class ActionScriptSafeDeleteTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testMethodName;

  @BeforeEach
  void setUp(TestInfo testInfo) throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    myFixture.setTestDataPath(FlexTestUtils.getTestDataPath("/safeDelete/"));
  }

  @Test
  public void testSafeDelete5() {
    doTest("", "js2");
  }

  @Test
  public void testSafeDelete6() {
    doTest("_2", "js2");
    doTest("_3", "js2");
  }

  @Test
  public void testDeleteClass() {
    doTest("_1", "as", false);
    doTest("_2", "as", false);
    doTest("_3", "as", true);
  }

  private void doTest(String suffix, String ext) {
    doTest(suffix, ext, false);
  }

  private void doTest(String suffix, String ext, boolean checkFileDeleted) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final String testName = PlatformTestUtil.getTestName(testMethodName, true);
    PsiFile psiFile = myFixture.configureByFile(testName + suffix + "." + ext);
    final PsiElement psiElement = ReadAction.computeBlocking(() -> myFixture.getElementAtCaret());
    assertNotNull(psiElement);
    assertTrue(ReadAction.computeBlocking(() -> SafeDeleteProcessor.validElement(psiElement)), "Safe delete should be available");

    EdtTestUtil.runInEdtAndWait(() -> new SafeDeleteHandler().invoke(
      myFixture.getProject(),
      new PsiElement[]{psiElement},
      DataManager.getInstance().getDataContext()
    ));

    if (checkFileDeleted) {
      assertFalse(psiFile.isValid(), psiFile.getName() + " not deleted");
    }
    else {
      myFixture.checkResultByFile(testName + suffix + "_after." + ext);
    }
  }
}
