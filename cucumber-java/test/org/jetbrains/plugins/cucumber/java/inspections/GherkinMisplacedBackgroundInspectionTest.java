package org.jetbrains.plugins.cucumber.java.inspections;

import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.inspections.GherkinMisplacedBackgroundInspection;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

@TestApplication
public class GherkinMisplacedBackgroundInspectionTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber2ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaInspectionTestUtil.BASE_PATH);

  @Test
  public void testMisplacedBackground() {
    doTest();
  }

  protected void doTest() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.enableInspections(new GherkinMisplacedBackgroundInspection());
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myFixture.configureByFile(myFixture.getTestName(true) + "/test.feature");
    myFixture.testHighlighting(true, true, true);
  }
}

