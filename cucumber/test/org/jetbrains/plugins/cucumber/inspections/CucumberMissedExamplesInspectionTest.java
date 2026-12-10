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
@TestDataPath("$PROJECT_ROOT/contrib/cucumber/testData/inspections/missedExamples")
public class CucumberMissedExamplesInspectionTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private final TestFixture<String> testNameFixture = testNameFixture();

  @BeforeEach
  void setUp() {
    codeInsightFixture.get().enableInspections(CucumberMissedExamplesInspection.class);
  }

  @Test
  public void testScenarioOutlineWithMissedExamples() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.testHighlighting(false, false, false, testNameFixture.get() + ".feature");
  }

  @Test
  public void testCorrectScenarioOutline() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.testHighlighting(false, false, false, testNameFixture.get() + ".feature");
  }

  @Test
  public void testQuickFixIfSeveralStepsWithParams() {
    doQuickFixTest();
  }

  @Test
  public void testQuickFixIfStepHasSeveralSubstitutions() {
    doQuickFixTest();
  }

  @Test
  public void testQuickFixIfSubstitutionWasMentionedSeveralTimes() {
    doQuickFixTest();
  }

  @Test
  public void testQuickFixForSubstitutionWithoutName() {
    doQuickFixTest();
  }

  @Test
  public void testQuickFixForOutlineWithoutSubstitutions() {
    doQuickFixTest();
  }

  @Test
  public void testQuickFixForSubstitutionWithSymbolCharacters() {
    doQuickFixTest();
  }

  @Test
  public void testQuickFixForSubstitutionInMultilineArgument() {
    doQuickFixTest();
  }

  @Test
  public void testQuickFixForNotSubstitutionInMultilineArgument() {
    doQuickFixTest();
  }

  @Test
  public void testQuickFixForInternationalizedFeature() {
    doQuickFixTest();
  }

  private void doQuickFixTest() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    String name = testNameFixture.get();
    myFixture.configureByFile(name + ".feature");

    List<IntentionAction> fixes = myFixture.getAllQuickFixes();
    IntentionAction quickFix = CodeInsightTestUtil.findIntentionByText(fixes, "Create Examples Section");
    assertNotNull(quickFix);
    myFixture.launchAction(quickFix);

    myFixture.checkResultByFile(name + ".after.feature");
  }
}
