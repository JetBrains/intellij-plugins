// Copyright 2000-2018 JetBrains s.r.o.
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
package org.jetbrains.plugins.cucumber;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.testNameFixture;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/cucumber/testData/typing")
public class GherkinTypingTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private final TestFixture<String> testNameFixture = testNameFixture();

  @Test
  public void testEnterAfterComment() {
    doTest("\n");
  }

  @Test
  public void testAutoIndentTableCellSingleColumn() {
    doTest("|");
  }

  @Test
  public void testAutoIndentTableCellMultipleColumns() {
    doTest("|");
  }

  @Test
  public void testEnterKeepsClosedPyStringUnchanged() {
    doTest("\n");
  }

  @Test
  public void testEnterAddsClosingQuotesForUnclosedPyString() {
    doTest("\n");
  }

  @Test
  public void testEnterCreatesIndentInsideFeature() {
    doTest("\n");
  }

  @Test
  public void testEnterCreatesIndentAfterFeatureLine() {
    doTest("\n");
  }

  @Test
  public void testEnterInsertsClosingTripleQuotesAfterStep() {
    doTest("\n");
  }

  private void doTest(final @NotNull String toType) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    String testName = testNameFixture.get();
    myFixture.configureByFile(testName + ".feature");
    myFixture.type(toType);
    myFixture.checkResultByFile(testName + "_after.feature");
  }
}
