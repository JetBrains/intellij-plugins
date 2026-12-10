package org.jetbrains.plugins.cucumber.java.actions;

import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

@TestDataPath("$CONTENT_ROOT/../testData/selectWord")
@TestApplication
public class GherkinStepParameterSelectionerTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber2ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "selectWord");

  @BeforeEach
  public void setUp() {
    codeInsight.get().configureByFile("MyStepdefs.java");
  }

  @Test
  public void testStepWithQuotedString() {
    doTest();
  }

  @Test
  public void testScenarioStepWithTag() {
    doTest();
  }

  private void doTest() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    EdtTestUtil.runInEdtAndWait(() -> CodeInsightTestUtil.doWordSelectionTestOnDirectory(myFixture, myFixture.getTestName(true), "feature"));
  }
}
