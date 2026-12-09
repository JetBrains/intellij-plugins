package com.intellij.flex.imports;

import com.intellij.application.options.CodeStyle;
import com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerEx;
import com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerImpl;
import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.flex.FlexTestOption;
import com.intellij.flex.FlexTestOptions;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.lang.javascript.JSTestUtils;
import com.intellij.lang.javascript.flex.FlexModuleType;
import com.intellij.lang.javascript.inspections.JSUnresolvedReferenceInspection;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.project.Project;
import com.intellij.psi.codeStyle.CodeStyleSettings;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.containers.ContainerUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.util.List;

import static com.intellij.lang.javascript.JSTestFixtures.jsProjectFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.codeInsightModuleFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

@TestApplication
public class FlexAutoImportsTest {
  private static final String EXPECTED_RESULT_FILE_SUFFIX = "expected";
  private static final String INPUT_DATA_FILE_SUFFIX = "input";
  private static final String MXML_FILE_EXTENSION = "mxml";
  private static final String AS_FILE_EXTENSION = "as";

  private static final TestFixture<Project> projectFixture = jsProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = codeInsightModuleFixture(projectFixture, FlexModuleType.MODULE_TYPE_ID);
  private String testMethodName;

  @BeforeEach
  void setUp(TestInfo testInfo) throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    FlexTestUtils.allowFlexVfsRootsFor(myFixture.getTestRootDisposable(), "");

    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    JSTestUtils.initJSIndexes(myFixture.getProject());
    FlexTestUtils.setupFlexSdk(myFixture.getModule(), PlatformTestUtil.getTestName(testMethodName, false), getClass(), myFixture.getTestRootDisposable());
    myFixture.enableInspections(JSUnresolvedReferenceInspection.class);
    myFixture.setTestDataPath(FlexTestUtils.getTestDataPath("imports/auto"));
  }

  @Test
  public void testVarStatement() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testVarStatementInPackage() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testVarStatementInPackageWithComments() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testVarStatementInClass() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testVarStatementInClassWithComments() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testVarStatementInPackageInClass() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testVarStatementInPackageInClassWithComments() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testOtherImportsPresent() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testOtherImportsPresentNoPackage() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testOtherImportsPresentNoClass() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testOtherImportsOnIncorrectPlace() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(AS_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testCdataSeveralSections() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(MXML_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testCdataOtherImportsPresent() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(MXML_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  public void testCdataOtherImportsOnIncorrectPlace() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
    launchImportIntention(MXML_FILE_EXTENSION, "com.test.Foo");
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testAnonymousHandler1() {
    launchImportIntention(MXML_FILE_EXTENSION, "mx.utils.Base64Decoder");
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testBeforePackage() {
    launchImportIntention(AS_FILE_EXTENSION, "mx.utils.Base64Decoder");
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testWrapImportStatement() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    CodeStyleSettings currentSettings = CodeStyle.getSettings(myFixture.getProject());
    int m = currentSettings.getDefaultRightMargin();
    currentSettings.setDefaultRightMargin(20);
    try {
      JSTestUtils.addClassesToProject(myFixture, true, "wwwwww.wwwwwwwwwwwww.wwwwwwwww.Wwwwwwwwwwwwwwwwwwww");
      launchImportIntention(AS_FILE_EXTENSION, "wwwwww.wwwwwwwwwwwww.wwwwwwwww.Wwwwwwwwwwwwwwwwwwww");
    }
    finally {
      currentSettings.setDefaultRightMargin(m);
    }
  }

  //@JSTestOptions({JSTestOption.WithFlexSdk})
  //public void testMxmlAttributeRequiresImport() throws Throwable {
  //  JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
  //  launchImportIntention(MXML_FILE_EXTENSION);
  //}

  //public void testMxmlAttributeRequiresImportCdataExists() throws Throwable {
  //  JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
  //  launchImportIntention(MXML_FILE_EXTENSION);
  //}

  //public void testMxmlAttributeRequiresImportNoCdataInMxScript() throws Throwable {
  //  JSTestUtils.addClassesToProject(myFixture, true, "com.test.Foo");
  //  launchImportIntention(MXML_FILE_EXTENSION);
  //}

  static String getInputDataFileName(final String testName, final String fileExtension) {
    return testName + "." + INPUT_DATA_FILE_SUFFIX + "." + fileExtension;
  }

  static String getExpectedResultFileName(final String testName, final String fileExtension) {
    return testName + "." + EXPECTED_RESULT_FILE_SUFFIX + "." + fileExtension;
  }

  private String getThisTestExpectedResultFileName(final String fileExtension) {
    return getExpectedResultFileName(PlatformTestUtil.getTestName(testMethodName, true), fileExtension);
  }

  private String getThisTestInputFileName(final String fileExtension) {
    return getInputDataFileName(PlatformTestUtil.getTestName(testMethodName, true), fileExtension);
  }

  private void launchImportIntention(final String fileExtension, String className) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    String hint = className + "?";
    List<IntentionAction> list = getIntentions(getThisTestInputFileName(fileExtension), hint);
    myFixture.launchAction(assertThat(list).singleElement().actual());
    myFixture.checkResultByFile(getThisTestExpectedResultFileName(fileExtension));
  }


  private List<IntentionAction> getIntentions(final String fileName, final String hint) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();

    List<IntentionAction> list = ContainerUtil.findAll(myFixture.getAvailableIntentions(fileName),
                                                       intentionAction -> intentionAction.getText().startsWith(hint));

    ApplicationManager.getApplication().runReadAction(() -> {
      Document document = myFixture.getEditor().getDocument();
      int offset = myFixture.getEditor().getCaretModel().getOffset();
      int line = document.getLineNumber(offset);
      boolean hasHint = !DaemonCodeAnalyzerEx.processHighlights(document, myFixture.getProject(), HighlightSeverity.ERROR,
                                                                document.getLineStartOffset(line),
                                                                document.getLineEndOffset(line), info -> !info.hasHint());
      if (!hasHint) {
        fail(
          "Auto import fix not found: " + DaemonCodeAnalyzerImpl.getHighlights(document, HighlightSeverity.INFORMATION, myFixture.getProject()));
      }
    });

    return list;
  }
}
