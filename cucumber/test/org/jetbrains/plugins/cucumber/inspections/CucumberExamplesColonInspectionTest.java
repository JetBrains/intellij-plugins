// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.inspections;

import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.fixtures.CodeInsightTestUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.testNameFixture;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/cucumber/testData/inspections/examplesColon")
public class CucumberExamplesColonInspectionTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private final TestFixture<String> testNameFixture = testNameFixture();

  @BeforeEach
  void setUp() {
    codeInsightFixture.get().enableInspections(CucumberExamplesColonInspection.class);
  }

  @Test
  public void testMissingColon() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.testHighlighting(false, false, false, testNameFixture.get() + ".feature");
  }

  @Test
  public void testCorrectExamples() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.testHighlighting(false, false, false, testNameFixture.get() + ".feature");
  }

  @Test
  public void testQuickFix() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    String name = testNameFixture.get();
    myFixture.configureByFile(name + ".feature");

    List<IntentionAction> fixes = myFixture.getAllQuickFixes();
    IntentionAction quickFix = CodeInsightTestUtil.findIntentionByText(fixes, "Add missing ':' after examples keyword");
    assertNotNull(quickFix);
    myFixture.launchAction(quickFix);

    myFixture.checkResultByFile(name + ".after.feature");
  }
}
