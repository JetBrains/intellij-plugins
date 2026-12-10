package org.jetbrains.plugins.cucumber.java.inspections;

import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

@TestApplication
public class CucumberJavaCreateStepTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumberJava8ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaInspectionTestUtil.BASE_PATH);

  @Test
  public void testCreateAllSteps() {
    CucumberJavaInspectionTestUtil.doCreateStepTest(codeInsight.get(), true);
  }

  @Test
  public void testStepWithSlash() {
    CucumberJavaInspectionTestUtil.doCreateStepTest(codeInsight.get(), false);
  }

  @Test
  public void testJava8Step() {
    CucumberJavaInspectionTestUtil.doCreateStepTest(codeInsight.get(), false);
  }

  @Test
  public void testCreateAllStepsInGherkin6() {
    CucumberJavaInspectionTestUtil.doCreateStepTest(codeInsight.get(), true);
  }
}
