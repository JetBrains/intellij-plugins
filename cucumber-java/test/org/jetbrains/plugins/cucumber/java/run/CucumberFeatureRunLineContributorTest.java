// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.java.run;

import com.intellij.execution.TestStateStorage;
import com.intellij.execution.lineMarker.RunLineMarkerContributor;
import com.intellij.execution.testframework.sm.runner.states.TestStateInfo;
import com.intellij.icons.AllIcons;
import com.intellij.openapi.application.ReadAction;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.jetbrains.plugins.cucumber.run.CucumberRunLineMarkerContributor;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class CucumberFeatureRunLineContributorTest {
  // A project for each test: TestStateStorage keeps the states that a test writes for the project.
  private final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber2ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight = cucumberJavaCodeInsightFixture(projectFixture, "");

  @Test
  public void testFeatureRunLineContributorWhenFeatureNeverHaveBeenRan() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    PsiFile file = myFixture.configureByText("test.feature", "Feature: My feature");
    RunLineMarkerContributor.Info info = getInfo(myFixture, file);
    assertNotNull(info);
    assertEquals(AllIcons.RunConfigurations.TestState.Run_run, info.icon);
  }

  @Test
  public void testFeatureRunLineContributorWhenFeatureHaveFailed() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    PsiFile file = myFixture.configureByText("test.feature", "Feature: My feature");
    TestStateStorage stateStorage = TestStateStorage.getInstance(myFixture.getProject());
    String testUrl = file.getVirtualFile().getUrl() + ":1";
    stateStorage.writeState(testUrl, new TestStateStorage.Record(TestStateInfo.Magnitude.FAILED_INDEX.getValue(), new Date(), 0, 0, "",
                                                                 "", ""));
    RunLineMarkerContributor.Info info = getInfo(myFixture, file);
    assertNotNull(info);
    assertEquals(AllIcons.RunConfigurations.TestState.Red2, info.icon);
  }

  @Test
  public void testFeatureRunLineContributorWhenFeatureHaveSucceeded() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    PsiFile file = myFixture.configureByText("test.feature", "Feature: My feature");
    TestStateStorage stateStorage = TestStateStorage.getInstance(myFixture.getProject());
    String testUrl = file.getVirtualFile().getUrl() + ":1";
    stateStorage.writeState(testUrl, new TestStateStorage.Record(TestStateInfo.Magnitude.PASSED_INDEX.getValue(), new Date(), 0, 0, "",
                                                                 "", ""));
    RunLineMarkerContributor.Info info = getInfo(myFixture, file);
    assertNotNull(info);
    assertEquals(AllIcons.RunConfigurations.TestState.Green2, info.icon);
  }

  private static RunLineMarkerContributor.Info getInfo(LightJavaCodeInsightTestFixture myFixture, PsiFile file) {
    return ReadAction.computeBlocking(() -> new CucumberRunLineMarkerContributor().getInfo(file.findElementAt(myFixture.getCaretOffset())));
  }
}
