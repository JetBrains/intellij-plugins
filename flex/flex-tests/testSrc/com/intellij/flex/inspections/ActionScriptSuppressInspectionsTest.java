// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.inspections;

import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.inspections.JSUnresolvedReferenceInspection;
import com.intellij.lang.javascript.inspections.JSUnusedLocalSymbolsInspection;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class ActionScriptSuppressInspectionsTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testMethodName;


  private String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("/inspections/Suppress");
  }

  @BeforeEach
  void setUp(TestInfo testInfo) throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    myFixture.setTestDataPath(getTestDataPath());
    myFixture.enableInspections(new JSUnresolvedReferenceInspection());
  }

  @Test
  public void testJSUnresolvedFunctionForJS2() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.enableInspections(new JSUnusedLocalSymbolsInspection());
    doTest("js2", "unusedLocalSymbols/");
  }

  private void doTest(final String ext, final @NotNull String dirName) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    String name = PlatformTestUtil.getTestName(testMethodName, false);
    myFixture.configureByFile(dirName + name + "_before." + ext);
    IntentionAction action = ContainerUtil.getFirstItem(myFixture.filterAvailableIntentions("Suppress for statement"));
    assertNotNull(action);
    myFixture.launchAction(action);
    myFixture.checkResultByFile(dirName + name + "_after." + ext);
  }
}
