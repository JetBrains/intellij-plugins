package com.intellij.flex.imports;

import com.intellij.application.options.CodeStyle;
import com.intellij.codeInsight.actions.OptimizeImportsAction;
import com.intellij.flex.FlexTestOption;
import com.intellij.flex.FlexTestOptions;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.ide.DataManager;
import com.intellij.lang.javascript.JSTestUtils;
import com.intellij.lang.javascript.flex.FlexModuleType;
import com.intellij.lang.javascript.formatter.ECMA4CodeStyleSettings;
import com.intellij.lang.javascript.formatter.JSCodeStyleSettings;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.Project;
import com.intellij.psi.codeStyle.CodeStyleSettings;
import com.intellij.psi.formatter.xml.XmlCodeStyleSettings;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.lang.javascript.JSTestFixtures.jsProjectFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.codeInsightModuleFixture;

@TestApplication
public class FlexOptimizeImportsTest {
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
    myFixture.setTestDataPath(FlexTestUtils.getTestDataPath("imports/optimize"));
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsPositioning() {
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsPositioningWithComments() {
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  public void testImportsPositioningMxml1() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.foo.BaseAs", "com.foo.Smth");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  public void testImportsFqn1() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassA", "com.a.ClassB", "com.a.ClassC", "com.foo.Base3");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  public void testImportsFqn2() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassA", "com.b.ClassA", "com.c.ClassB", "com.c.ClassC", "com.d.ClassA");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  public void testImportsFqn3() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassA");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  public void testImportsFqn4() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassA", "com.a.ClassB", "com.b.ClassA", "com.c.ClassC");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsFqn5() {
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  public void testImportsFqn6() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassA", "com.b.ClassA");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  public void testImportsFqn7() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassA", "com.a.ClassB", "com.b.ClassB", "com.b.ClassC");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsInMxml1() {
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testRemoveUnusedAndSortImports() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.SamePackClass", "com.test.pack1.ClassName", "com.test.pack2.ClassName",
                                    "com.test.pack3.ClassName");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsInMxml2() {
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsInMxml3() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassB");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsInMxml4() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassA", "com.a.ClassB");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsInMxml5() {
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsInMxml6() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.addFileToProject("Included2.as", "import mx.rpc.AbstractService;");
    myFixture.addFileToProject("Included.as", "include \"Included2.as\"");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsWithInclude1() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.addFileToProject("Included2.as", "var t : AbstractService;");
    myFixture.addFileToProject("Included.as", "include \"Included2.as\"");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsWithInclude2() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.addFileToProject("Included2.as", "var t : AbstractService;");
    myFixture.addFileToProject("Included.as", "include \"Included2.as\"");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImportsWithInclude3() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.addFileToProject("Included2.as", "var t : AbstractService;");
    myFixture.addFileToProject("Included.as", "include \"Included2.as\"");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testNamesakeFqn() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.foo.Foo");
    JSTestUtils.addClassesToProject(myFixture, false, "com.bar.Foo");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testInlineComponents() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.Class1", "com.a.Class2", "com.a.Class3", "com.a.Class4");
    myFixture.addFileToProject("InlineComponents_2.as", "function zz() { var tt : Class4; }");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImplicitImports1() {
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImplicitImports2() {
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testImplicitImports3() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.foo.IFactory");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testAmbiguous1() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.test.UIComponent");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testAmbiguous2() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.bar.UIComponent");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testAmbiguous3() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final CodeStyleSettings styleSettings = CodeStyle.getSettings(myFixture.getProject());
    XmlCodeStyleSettings xmlSettings = styleSettings.getCustomSettings(XmlCodeStyleSettings.class);
    int aroundCDataBefore = xmlSettings.XML_WHITE_SPACE_AROUND_CDATA;
    xmlSettings.XML_WHITE_SPACE_AROUND_CDATA = XmlCodeStyleSettings.WS_AROUND_CDATA_NEW_LINES;
    JSTestUtils.addClassesToProject(myFixture, true, "com.a.ClassB", "com.b.ClassB");
    runOptimizeAction(MXML_FILE_EXTENSION);
    xmlSettings.XML_WHITE_SPACE_AROUND_CDATA = aroundCDataBefore;
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testAmbiguous4() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.example.idea.Map", "zzz.Map");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testQualifiedConstructor() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.foo.MyClass", "com.foo.MyClass2", "com.foo.Ambiguous", "test.Ambiguous");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testCoverByStar() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.Base", "com.Other");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testNoSemicolons() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "foo.MyClass", "foo.MyClass2", "bar.MyClass3");
    final JSCodeStyleSettings codeStyleSettings =
      CodeStyle.getSettings(myFixture.getProject()).getCustomSettings(ECMA4CodeStyleSettings.class);
    boolean b = codeStyleSettings.USE_SEMICOLON_AFTER_STATEMENT;
    codeStyleSettings.USE_SEMICOLON_AFTER_STATEMENT = false;
    try {
      runOptimizeAction(AS_FILE_EXTENSION);
    }
    finally {
      codeStyleSettings.USE_SEMICOLON_AFTER_STATEMENT = b;
    }
  }

  @Test
  public void testConditionalCompileBlock() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.Class1", "com.Class2");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions({FlexTestOption.WithFlexFacet, FlexTestOption.WithGumboSdk})
  public void testDataGridColumn() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.example.flex.ui.utils.Icons");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  public void testNoReplacementForPartOfPackage() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.foo");
    runOptimizeAction(AS_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  public void testNoBlankLines() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.Foo", "com.Bar", "com.Zzz");
    runOptimizeAction(MXML_FILE_EXTENSION);
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  public void testNoBlankLines2() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    JSTestUtils.addClassesToProject(myFixture, true, "com.Foo", "com.Bar", "com.Zzz");
    final CodeStyleSettings styleSettings = CodeStyle.getSettings(myFixture.getProject());
    XmlCodeStyleSettings xmlSettings = styleSettings.getCustomSettings(XmlCodeStyleSettings.class);
    boolean b = xmlSettings.XML_KEEP_WHITE_SPACES_INSIDE_CDATA;
    try {
      xmlSettings.XML_KEEP_WHITE_SPACES_INSIDE_CDATA = true;
      runOptimizeAction(MXML_FILE_EXTENSION);
    }
    finally {
      xmlSettings.XML_KEEP_WHITE_SPACES_INSIDE_CDATA = b;
    }
  }

  static String getInputDataFileName(final String testName, final String fileExtension) {
    return testName + "." + INPUT_DATA_FILE_SUFFIX + "." + fileExtension;
  }

  static String getExpectedResultFileName(final String testName, final String fileExtension) {
    return testName + "." + EXPECTED_RESULT_FILE_SUFFIX + "." + fileExtension;
  }

  private String getThisTestExpectedResultFileName(final String fileExtension) {
    return getExpectedResultFileName(PlatformTestUtil.getTestName(testMethodName, false), fileExtension);
  }

  private String getThisTestInputFileName(final String fileExtension) {
    return getInputDataFileName(PlatformTestUtil.getTestName(testMethodName, false), fileExtension);
  }

  private void runOptimizeAction(final String fileExtension) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(getThisTestInputFileName(fileExtension));
    EdtTestUtil.runInEdtAndWait(() -> {
      OptimizeImportsAction.actionPerformedImpl(DataManager.getInstance().getDataContext(myFixture.getEditor().getContentComponent()));
      FileDocumentManager.getInstance().saveAllDocuments();
    });
    myFixture.checkResultByFile(getThisTestExpectedResultFileName(fileExtension));
  }
}
