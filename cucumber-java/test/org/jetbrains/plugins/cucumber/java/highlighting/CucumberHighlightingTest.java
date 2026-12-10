package org.jetbrains.plugins.cucumber.java.highlighting;

import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.inspections.CucumberStepInspection;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

@TestApplication
public class CucumberHighlightingTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber7ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "highlighting");

  @Test
  public void testStepParameter() {
    doTest();
  }

  @Test
  public void testScenarioParameter() {
    doTest();
  }

  @Test
  public void testStepWithDocstring() {
    doTest();
  }

  @Test
  public void testOrGroup() {
    doTest();
  }

  @Test
  public void testAmbiguousStep() {
    doTest();
  }

  protected void doTest() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.enableInspections(new CucumberStepInspection());
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myFixture.configureByFile(myFixture.getTestName(true) + "/test.feature");
    myFixture.testHighlighting(true, true, true);
  }
}
