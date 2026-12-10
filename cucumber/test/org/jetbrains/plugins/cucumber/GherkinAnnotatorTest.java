// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.psi.GherkinFileType;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.testNameFixture;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/cucumber/testData/annotator")
public class GherkinAnnotatorTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private final TestFixture<String> testNameFixture = testNameFixture();

  @Test
  public void testTextInTheMiddleOfScenario() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText(GherkinFileType.INSTANCE,
                              """
                                Feature: test 1
                                  Scenario: test
                                    Given test
                                    <error descr="Unexpected element">Given</error>""");
    myFixture.testHighlighting();
  }

  @Test
  public void testTextAsScenarioDescription() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText(GherkinFileType.INSTANCE,
                              """
                                Feature: test 1
                                  Scenario: test
                                    Given
                                    Given test""");
    myFixture.testHighlighting();
  }

  @Test
  public void testExamplesHeaderCells() {
    codeInsightFixture.get().testHighlighting(false, true, false, testNameFixture.get() + ".feature");
  }
}
