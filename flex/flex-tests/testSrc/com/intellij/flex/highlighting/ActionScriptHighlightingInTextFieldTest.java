package com.intellij.flex.highlighting;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.flex.util.JSDaemonAnalyzerTestCase;
import com.intellij.lang.javascript.psi.JSExpressionCodeFragment;
import com.intellij.lang.javascript.refactoring.ui.JSEditorTextField;
import com.intellij.lang.javascript.ui.ActionScriptPackageChooserDialog;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.ExpectedHighlightingData;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.intellij.flex.util.FlexHeavyFixtures.flexHeavyProjectFixture;

@TestApplication
public class ActionScriptHighlightingInTextFieldTest extends JSDaemonAnalyzerTestCase {
  private static final TestFixture<Project> ourProjectFixture = flexHeavyProjectFixture();

  public ActionScriptHighlightingInTextFieldTest() {
    super(ourProjectFixture);
  }

  @NonNls private static final String BASE_PATH = "/js2_highlighting/";

  @BeforeEach
  void setUp() throws Exception {
    FlexTestUtils.allowFlexVfsRootsFor(getTestRootDisposable(), "");
  }

  @Override
  protected void setUpJdk() {
    FlexTestUtils.setupFlexSdk(myModule, getTestName(false), getClass(), getTestRootDisposable());
  }

  @Override
  protected String getBasePath() {
    return BASE_PATH;
  }

  @NotNull
  @Override
  protected String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("");
  }

  @Override
  protected String getExtension() {
    return "js2";
  }

  private void doTestForEditorTextField(JSExpressionCodeFragment fragment) {
    myFile = fragment;

    final JSEditorTextField editorTextField = EdtTestUtil.runInEdtAndGet(() -> {
      Document document = PsiDocumentManager.getInstance(myProject).getDocument(fragment);
      final JSEditorTextField textField = new JSEditorTextField(myProject, document);
      textField.addNotify(); // initialize editor
      myEditor = textField.getEditor();
      return textField;
    });

    try {
      checkHighlighting(new ExpectedHighlightingData(editorTextField.getDocument(), true, true, true));
    }
    finally {
      EdtTestUtil.runInEdtAndWait(() -> {
        editorTextField.removeNotify();
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
      });
    }
  }

  @Test
  public void testPackageNameCombo() {
    configureByFiles(BASE_PATH + getTestName(false), BASE_PATH + getTestName(false) + "/foo/dummy.txt");
    PsiFile fragment = EdtTestUtil.runInEdtAndGet(
      () -> ActionScriptPackageChooserDialog.createPackageReferenceEditor("foo", myProject, "", GlobalSearchScope.projectScope(myProject), "").getPsiFile());
    doTestForEditorTextField((JSExpressionCodeFragment)fragment);
  }

  @Test
  public void testPackageNameCombo2() {
    configureByFiles(BASE_PATH + getTestName(false), BASE_PATH + getTestName(false) + "/foo/dummy.txt");
    PsiFile fragment = EdtTestUtil.runInEdtAndGet(
      () -> ActionScriptPackageChooserDialog.createPackageReferenceEditor("<error>foo2</error>", myProject, "", GlobalSearchScope.projectScope(myProject), "").getPsiFile());
    doTestForEditorTextField((JSExpressionCodeFragment)fragment);
  }
}
