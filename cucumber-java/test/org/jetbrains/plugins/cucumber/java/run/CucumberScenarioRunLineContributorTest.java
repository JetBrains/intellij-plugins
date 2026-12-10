// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.java.run;

import com.intellij.execution.TestStateStorage;
import com.intellij.execution.lineMarker.RunLineMarkerContributor;
import com.intellij.execution.testframework.sm.runner.states.TestStateInfo;
import com.intellij.icons.AllIcons;
import com.intellij.openapi.application.ReadAction;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.jetbrains.plugins.cucumber.psi.GherkinFile;
import org.jetbrains.plugins.cucumber.run.CucumberRunLineMarkerContributor;
import org.junit.jupiter.api.Test;

import javax.swing.Icon;
import java.util.Date;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class CucumberScenarioRunLineContributorTest {
  // A project for each test: TestStateStorage keeps the states that a test writes for the project.
  private final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber2ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight = cucumberJavaCodeInsightFixture(projectFixture, "");

  private static final String myTestFeature = """
    Feature: My feature
    
      Scenario: test
        Given a cat""";

  @Test
  public void testScenarioRunLineContributorWhenScenarioNeverHasBeenRan() {
    PsiFile file = codeInsight.get().configureByText("test.feature", myTestFeature);
    PsiElement element = findScenarioElement(file);
    checkInfo(element, AllIcons.RunConfigurations.TestState.Run_run);
  }

  @Test
  public void testScenarioRunLineContributorWhenScenarioHaveFailed() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    PsiFile file = myFixture.configureByText("test.feature", myTestFeature);
    TestStateStorage stateStorage = TestStateStorage.getInstance(myFixture.getProject());
    String testUrl = file.getVirtualFile().getUrl() + ":3";
    stateStorage.writeState(testUrl, new TestStateStorage.Record(TestStateInfo.Magnitude.FAILED_INDEX.getValue(), new Date(), 0, 0, "",
                                                                 "", ""));
    PsiElement element = findScenarioElement(file);
    checkInfo(element, AllIcons.RunConfigurations.TestState.Red2);
  }

  @Test
  public void testScenarioRunLineContributorWhenScenarioHaveSucceeded() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    PsiFile file = myFixture.configureByText("test.feature", myTestFeature);
    TestStateStorage stateStorage = TestStateStorage.getInstance(myFixture.getProject());
    String testUrl = file.getVirtualFile().getUrl() + ":3";
    stateStorage.writeState(testUrl, new TestStateStorage.Record(TestStateInfo.Magnitude.PASSED_INDEX.getValue(), new Date(), 0, 0, "",
                                                                 "", ""));
    PsiElement element = findScenarioElement(file);
    checkInfo(element, AllIcons.RunConfigurations.TestState.Green2);
  }

  private static PsiElement findScenarioElement(PsiFile file) {
    return ReadAction.computeBlocking(() -> ((GherkinFile)file).getFeatures()[0].getScenarios()[0].findElementAt(0));
  }

  private static void checkInfo(PsiElement element, Icon run) {
    RunLineMarkerContributor.Info info = ReadAction.computeBlocking(() -> new CucumberRunLineMarkerContributor().getInfo(element));
    assertNotNull(info);
    assertEquals(run, info.icon);
  }
}
