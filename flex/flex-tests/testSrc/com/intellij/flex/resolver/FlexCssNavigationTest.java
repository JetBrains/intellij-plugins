package com.intellij.flex.resolver;

import com.intellij.codeInsight.TargetElementUtil;
import com.intellij.flex.FlexTestOption;
import com.intellij.flex.FlexTestOptions;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.flex.util.JSDaemonAnalyzerTestCase;
import com.intellij.lang.javascript.JSTestUtils;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiReference;
import com.intellij.psi.css.CssClass;
import com.intellij.psi.css.CssSelectorSuffix;
import com.intellij.psi.impl.source.resolve.reference.impl.PsiMultiReference;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilCore;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;

import static com.intellij.flex.util.FlexHeavyFixtures.flexHeavyProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class FlexCssNavigationTest extends JSDaemonAnalyzerTestCase {
  private static final TestFixture<Project> ourProjectFixture = flexHeavyProjectFixture();

  public FlexCssNavigationTest() {
    super(ourProjectFixture);
  }

  private static final @NonNls String BASE_PATH = "/flex_css_navigation/";

  private PsiElement @NotNull [] findTargetElements(String @NotNull ... filenames) {
    String[] fileNamesWithBasePath = new String[filenames.length];
    for (int i = 0, filenamesLength = filenames.length; i < filenamesLength; i++) {
      fileNamesWithBasePath[i] = BASE_PATH + filenames[i];
    }
    configureByFiles(null, fileNamesWithBasePath);
    return ReadAction.computeBlocking(() -> {
      Collection<PsiElement> targets;
      PsiReference reference = TargetElementUtil.findReference(myEditor);
      if (reference == null) {
        reference = JSTestUtils.findReferenceFromInjected(myEditor, myFile);
      }
      assertNotNull(reference);
      if (reference instanceof PsiMultiReference) {
        targets = new ArrayList<>();
        for (PsiReference ref : ((PsiMultiReference)reference).getReferences()) {
          targets.addAll(TargetElementUtil.getInstance().getTargetCandidates(ref));
        }
      }
      else {
        targets = TargetElementUtil.getInstance().getTargetCandidates(reference);
      }
      assertTrue(targets.size() > 0, "Target elements not found");
      return PsiUtilCore.toPsiElementArray(targets);
    });
  }

  @NotNull
  @Override
  protected String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("");
  }

  @BeforeEach
  void setUp() throws Exception {
    FlexTestUtils.allowFlexVfsRootsFor(getTestRootDisposable(), "");
    JSTestUtils.initJSIndexes(getProject());
  }

  @Override
  protected String getBasePath() {
    return BASE_PATH;
  }

  @Override
  protected String getExtension() {
    return "as";
  }

  @Override
  protected void setUpJdk() {
    FlexTestUtils.setupFlexSdk(myModule, getTestName(false), getClass(), getTestRootDisposable());
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testCssStyleReference1() {
    PsiElement[] elements = findTargetElements(getTestName(false) + ".mxml");
    assertEquals(1, elements.length);
    assertInstanceOf(CssSelectorSuffix.class, elements[0]);
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testCssStyleReference2() {
    PsiElement[] elements = findTargetElements(getTestName(false) + ".css");
    boolean flag = false;
    for (PsiElement element : elements) {
      if (element instanceof CssSelectorSuffix) {
        flag = true;
        break;
      }
    }
    assertTrue(flag);
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testCssStyleReference3() {
    PsiElement[] elements = findTargetElements(getTestName(false) + ".mxml");
    assertEquals(1, elements.length);
    assertInstanceOf(CssSelectorSuffix.class, elements[0]);
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testCssPropertyReference() {
    PsiElement[] elements = findTargetElements(getTestName(false) + ".mxml");
    assertEquals(1, elements.length);
    assertInstanceOf(JSAttributeNameValuePair.class, elements[0]);
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testCssClassPropertyValue() {
    PsiElement[] elements = findTargetElements(getTestName(false) + ".css");
    assertEquals(1, elements.length);
    assertInstanceOf(CssSelectorSuffix.class, elements[0]);
  }

  @FlexTestOptions({FlexTestOption.WithFlexFacet, FlexTestOption.WithGumboSdk})
  @Test
  public void testCssTypeReference() {
    PsiElement[] elements = findTargetElements(getTestName(false) + ".css");
    assertEquals(1, elements.length);
    assertInstanceOf(JSClass.class, elements[0]);
    assertEquals(ReadAction.computeBlocking(() -> ((JSClass)elements[0]).getQualifiedName()), "spark.components.Button");
  }

  @FlexTestOptions({FlexTestOption.WithFlexFacet, FlexTestOption.WithGumboSdk})
  @Test
  public void testCssTypeReference1() {
    PsiElement[] elements = findTargetElements(getTestName(false) + ".css");
    assertEquals(1, elements.length);
    assertInstanceOf(JSAttributeNameValuePair.class, elements[0]);
    final JSClass jsClass = ReadAction.computeBlocking(() -> PsiTreeUtil.getParentOfType(elements[0], JSClass.class));
    assertNotNull(jsClass);
    assertEquals(ReadAction.computeBlocking(() -> jsClass.getQualifiedName()), "spark.components.Button");
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testStyleName1() {
    final PsiElement[] elements = findTargetElements(getTestName(false) + ".mxml");
    assertEquals(1, elements.length);
    assertInstanceOf(CssClass.class, elements[0]);
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testStyleName2() {
    final PsiElement[] elements = findTargetElements(getTestName(false) + ".mxml");
    assertEquals(1, elements.length);
    assertInstanceOf(CssClass.class, elements[0]);
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testStyleName3() {
    final PsiElement[] elements = findTargetElements(getTestName(false) + ".mxml");
    assertEquals(1, elements.length);
    assertInstanceOf(CssClass.class, elements[0]);
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testStyleName4() {
    final PsiElement[] elements = findTargetElements(getTestName(false) + ".mxml");
    assertEquals(1, elements.length);
    assertInstanceOf(CssClass.class, elements[0]);
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testStyleName5() {
    final PsiElement[] elements = findTargetElements(getTestName(false) + ".mxml");
    assertEquals(1, elements.length);
    assertInstanceOf(CssClass.class, elements[0]);
  }
}
