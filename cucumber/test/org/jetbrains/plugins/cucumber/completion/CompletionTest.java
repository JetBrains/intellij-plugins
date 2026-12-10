package org.jetbrains.plugins.cucumber.completion;

import com.intellij.codeInsight.lookup.Lookup;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.testNameFixture;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/cucumber/testData/completion/insert")
public class CompletionTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private final TestFixture<String> testNameFixture = testNameFixture();

  @Test
  public void testOutline() {
    doTest();
  }

  @Test
  public void testOutlineWithoutColon() {
    doTest();
  }

  private void doTest() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final String testName = testNameFixture.get();
    myFixture.configureByFile(testName + ".feature");
    LookupElement[] result = myFixture.completeBasic();

    LookupElement scenarioOutlineLookupElement = null;
    for (LookupElement lookupElement : result) {
      if (lookupElement.getUserDataString().contains("Scenario")) {
        scenarioOutlineLookupElement = lookupElement;
        break;
      }
    }
    assert scenarioOutlineLookupElement != null;
    myFixture.getLookup().setCurrentItem(scenarioOutlineLookupElement);
    EdtTestUtil.runInEdtAndWait(() -> myFixture.finishLookup(Lookup.REPLACE_SELECT_CHAR));

    myFixture.checkResultByFile(testName + "_after.feature");
  }
}
