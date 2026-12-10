// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.java.intentions;

import com.intellij.idea.TestFor;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.CucumberBundle;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.CodeInsightTestUtil.doIntentionTest;
import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

@TestApplication
public class ConvertScenarioTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber7ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "intentions");

  @Test
  public void testOptionalParameter() {
    doTest();
  }

  @Test
  public void testTheSameParameterNamesInDifferentSteps() {
    doTest();
  }

  @Test
  public void testAnnotationStepWithParameter() {
    doTest();
  }

  @Test
  @TestFor(issues = "IDEA-379823")
  public void testLambdaStepWithParameter() {
    doTest();
  }

  @Test
  @TestFor(issues = "IDEA-379823")
  public void testLambdaStepWithCustomParameter() {
    doTest();
  }

  private void doTest() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    String projectDirectory = myFixture.getTestName(true);
    myFixture.copyDirectoryToProject(projectDirectory, "");
    String intentionName = CucumberBundle.message("intention.convert.scenario.to.outline.name");
    EdtTestUtil.runInEdtAndWait(
      () -> doIntentionTest(myFixture, intentionName, projectDirectory + "/test.feature", projectDirectory + "/test_after.feature"));
  }
}
