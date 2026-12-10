package org.jetbrains.plugins.cucumber.completion;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.fixtures.CompletionTester;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.psi.GherkinFileType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.testNameFixture;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/cucumber/testData/completion/variants")
public class CucumberCompletionVariantsTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private final TestFixture<String> testNameFixture = testNameFixture();

  private CompletionTester myCompletionTester;

  @Test
  public void testScenarioPriority() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testInRule() throws Throwable {
    doTestVariants();
  }

  private void doTestVariants() throws Throwable {
    myCompletionTester.doTestVariantsInner(testNameFixture.get() + ".feature", GherkinFileType.INSTANCE);
  }

  @BeforeEach
  void setUp() {
    myCompletionTester = new CompletionTester(codeInsightFixture.get());
  }
}
