// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.inspections;

import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.fixtures.CodeInsightTestUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.psi.GherkinFileType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;

@TestApplication
public class GherkinScenarioToOutlineInspectionTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);

  @Test
  public void testScenarioWithExamples() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.enableInspections(GherkinScenarioToScenarioOutlineInspection.class);

    myFixture.configureByText(
      GherkinFileType.INSTANCE,
      """
        Feature: test
          <error descr="Only Scenario Outline could have an Examples">Scenario</error>: b
            Given step
            Examples:
              | target         | version |
              | Object.desc    | <0.9.0  |"""
    );

    myFixture.checkHighlighting(false, false, false);

    List<IntentionAction> fixes = myFixture.getAllQuickFixes();
    IntentionAction quickFix= CodeInsightTestUtil.findIntentionByText(fixes, "Convert Scenario to Scenario Outline");
    myFixture.launchAction(quickFix);

    myFixture.checkResult(
      """
        Feature: test

          Scenario Outline: b
            Given step
            Examples:
              | target      | version |
              | Object.desc | <0.9.0  |"""
    );
  }
}
