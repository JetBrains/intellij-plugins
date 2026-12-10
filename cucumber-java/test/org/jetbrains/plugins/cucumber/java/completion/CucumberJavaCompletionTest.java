package org.jetbrains.plugins.cucumber.java.completion;

import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.lang.documentation.ide.IdeDocumentationTargetProvider;
import com.intellij.openapi.application.ReadAction;
import com.intellij.platform.backend.documentation.DocumentationData;
import com.intellij.platform.backend.documentation.DocumentationTarget;
import com.intellij.platform.backend.documentation.impl.ImplKt;
import com.intellij.testFramework.fixtures.CompletionTester;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.jetbrains.plugins.cucumber.psi.GherkinFileType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class CucumberJavaCompletionTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber2ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "completion" + File.separator);

  private CompletionTester myCompletionTester;

  @AfterEach
  public void tearDown() {
    myCompletionTester = null;
  }

  @Test
  public void testStepWithRegExGroups() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testStepWithRegex() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testStepWithQuestionMark() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testStepWithInterpolation() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testStepWithGroupInsideGroup() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testStepWithNumberStartingWithDot() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testWordOrder() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testCompletionForNonCapturingTokens() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testCompletionForOrGroup() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testCompletionForInt() throws Throwable {
    doTestVariants();
  }

  @Test
  public void testNoCompletionInTable() throws Throwable {
    doTestVariants();
  }

  private void doTestVariants() throws Throwable {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myCompletionTester.doTestVariantsInner(myFixture.getTestName(true) + File.separator + myFixture.getTestName(true) + ".feature", GherkinFileType.INSTANCE);
  }

  @BeforeEach
  public void setUp() {
    myCompletionTester = new CompletionTester(codeInsight.get());
  }


  /// Test for IDEA-383824.
  @Test
  public void testStepCompletionDocumentation() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myFixture.configureByFile(myFixture.getTestName(true) + File.separator + myFixture.getTestName(true) + ".feature");

    LookupElement[] lookupElements = myFixture.completeBasic();
    assertNotNull(lookupElements);

    LookupElement stepLookup = ContainerUtil.find(lookupElements, e -> e.getLookupString().contains("I am logged"));
    assertNotNull(stepLookup);

    IdeDocumentationTargetProvider targetProvider = IdeDocumentationTargetProvider.getInstance(myFixture.getProject());
    var targets = ReadAction.computeBlocking(() -> targetProvider.documentationTargets(myFixture.getEditor(), myFixture.getFile(), stepLookup));
    assertFalse(targets.isEmpty(), "Expected at least one documentation target for completion item");

    DocumentationTarget target = targets.getFirst();
    DocumentationData documentationData = ImplKt.computeDocumentationBlocking(ReadAction.computeBlocking(() -> target.createPointer()));
    assertNotNull(documentationData, "Documentation result should not be null for completion item");

    String html = documentationData.getHtml();
    assertNotNull(html, "Documentation HTML should not be null");
    assertTrue(html.contains("This step logs in a user"), "Documentation HTML should contain the Javadoc of the step's method");
  }
}
