// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.hil.codeinsight;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.InspectionsKt;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.TfTestUtils;
import org.intellij.terraform.hil.inspection.HILUnresolvedReferenceInspection;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;

@TestApplication
public class AddVariableTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testMethodName;

  @NotNull
  private String getTestDataPath() {
    return TfTestUtils.getTestDataPath() + "/hil/codeinsight/add-variable/";
  }

  @BeforeEach
  void setUp(TestInfo testInfo) throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    myFixture.setTestDataPath(getTestDataPath());
    InspectionsKt.enableInspectionTools(myFixture.getProject(), myFixture.getTestRootDisposable(), new HILUnresolvedReferenceInspection());
  }

  @Test
  public void testSimpleVariable() {
    doSingleTest();
  }

  private void doSingleTest() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile("before" + PlatformTestUtil.getTestName(testMethodName, false) + ".tf");
    var intention = myFixture.findSingleIntention("Add variable 'foobar'");
    myFixture.launchAction(intention);
    myFixture.checkResultByFile("after" + PlatformTestUtil.getTestName(testMethodName, false) + ".tf");
  }
}
