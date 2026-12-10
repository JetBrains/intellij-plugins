package org.jetbrains.plugins.cucumber.java.inspections;

import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

@TestApplication
public class CucumberJavaStepDefClassInDefaultPackageInspectionTest {
  private static final TestFixture<LightJavaProject> projectFixture = lightJavaProjectFixture();
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "inspections/stepDefClassInDefaultPackage");

  @BeforeEach
  public void setUp() {
    CucumberJavaInspectionTestUtil.addCucumberAnnotations(codeInsight.get());
  }

  @Test
  public void testStepDefClassInDefaultPackage() {
    doTest("StepDefClassInDefaultPackage.java");
  }

  @Test
  public void testStepDefClassInNamedPackage() {
    doTest("StepDefClassInNamedPackage.java");
  }

  protected void doTest(final String file) {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.enableInspections(new CucumberJavaStepDefClassInDefaultPackageInspection());
    myFixture.configureByFile(file);
    myFixture.testHighlighting(true, false, true);
  }
}
