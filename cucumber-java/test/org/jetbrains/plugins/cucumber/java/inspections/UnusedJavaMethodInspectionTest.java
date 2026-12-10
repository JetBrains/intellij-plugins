package org.jetbrains.plugins.cucumber.java.inspections;

import com.intellij.codeInspection.deadCode.UnusedDeclarationInspectionBase;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

@TestApplication
public class UnusedJavaMethodInspectionTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber7ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "inspections/unusedMethod");

  protected void doTest(String file) {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.enableInspections(new UnusedDeclarationInspectionBase(true));
    myFixture.copyDirectoryToProject(".", "");
    myFixture.configureByFile(file);
    myFixture.testHighlighting();
  }

  @Test
  public void testStepDefinition() {
    doTest("ShoppingStepdefs.java");
  }

  @Test
  public void testPrivateMethod() {
    doTest("PrivateMethod.java");
  }

  @Test
  public void testHooks() {
    doTest("Hooks.java");
  }
}
