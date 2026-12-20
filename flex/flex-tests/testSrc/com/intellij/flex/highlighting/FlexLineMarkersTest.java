// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.highlighting;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInsight.daemon.impl.HighlightInfoFilter;
import com.intellij.codeInsight.daemon.impl.analysis.XmlPathReferenceInspection;
import com.intellij.codeInsight.navigation.ImplementationSearcher;
import com.intellij.flex.FlexTestOption;
import com.intellij.flex.FlexTestOptions;
import com.intellij.flex.util.ActionScriptDaemonAnalyzerTestCase;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.flex.util.FlexUnitLibs;
import com.intellij.lang.javascript.JSTestOption;
import com.intellij.lang.javascript.JSTestOptions;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.search.JSFunctionsSearch;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.XmlHighlighterColors;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ModifiableRootModel;
import com.intellij.psi.PsiElement;
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageUtil;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.ExtensionTestUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;

import static com.intellij.codeInsight.daemon.impl.HighlightInfoFilter.EXTENSION_POINT_NAME;
import static com.intellij.flex.util.FlexHeavyFixtures.flexHeavyProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class FlexLineMarkersTest extends ActionScriptDaemonAnalyzerTestCase {
  private static final TestFixture<Project> ourProjectFixture = flexHeavyProjectFixture();

  public FlexLineMarkersTest() {
    super(ourProjectFixture);
  }

  @NonNls static final String BASE_PATH = "flex_highlighting";

  protected Runnable myAfterCommitRunnable = null;

  @Override
  protected Collection<HighlightInfo> defaultTest() {
    return doTestFor(true, getTestName(false) + ".mxml");
  }

  @Override
  protected void doCommitModel(@NotNull final ModifiableRootModel rootModel) {
    super.doCommitModel(rootModel);
    FlexTestUtils.setupFlexLib(myProject, getClass(), getTestName(false));
    FlexTestUtils.addFlexUnitLib(getClass(), getTestName(false), getModule(), FlexTestUtils.getTestDataPath("flexUnit"),
                                 FlexUnitLibs.FLEX_UNIT_0_9_SWC, FlexUnitLibs.FLEX_UNIT_4_SWC);
    if (myAfterCommitRunnable != null) {
      myAfterCommitRunnable.run();
    }
  }

  @NotNull
  @Override
  protected String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("");
  }

  @Override
  protected String getBasePath() {
    return BASE_PATH;
  }

  @Override
  protected String getExtension() {
    return "as";
  }

  @BeforeEach
  void setUp() throws Exception {
    FlexTestUtils.allowFlexVfsRootsFor(getTestRootDisposable(), "");
    myAfterCommitRunnable = null;
    enableInspectionTool(new XmlPathReferenceInspection());
    suppressXmlNSAnnotator();
  }

  private void suppressXmlNSAnnotator() {
    HighlightInfoFilter filter = (info, file) -> info.forcedTextAttributesKey != XmlHighlighterColors.XML_NS_PREFIX;
    ExtensionTestUtil.maskExtensions(EXTENSION_POINT_NAME, Collections.singletonList(filter), getTestRootDisposable());
  }

  @AfterEach
  void tearDown() throws Exception {
    myAfterCommitRunnable = null;
  }

  @Override
  protected void setUpJdk() {
    FlexTestUtils.setupFlexSdk(myModule, getTestName(false), getClass(), getTestRootDisposable());
  }

  @JSTestOptions({JSTestOption.WithLineMarkers, JSTestOption.AllowAstAccess})
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testOverridingMarkers() throws Exception {
    final String testName = getTestName(false);
    doTestFor(true, (Runnable)null, testName + ".mxml", testName + "_2.mxml");
    invokeNamedActionWithExpectedFileCheck(testName, "OverrideMethods", "mxml");
  }

  @JSTestOptions({JSTestOption.WithInfos, JSTestOption.WithSymbolNames, JSTestOption.AllowAstAccess})
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testHighlightStaticInstanceMembers() {
    defaultTest();
  }

  @JSTestOptions({JSTestOption.WithLineMarkers, JSTestOption.AllowAstAccess})
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testOverridingMarkersXmlBacked() {
    doTestFor(true, getTestName(false) + "_B.mxml", getTestName(false) + "_A.mxml", getTestName(false) + "_C.mxml",
              getTestName(false) + "_D.as", getTestName(false) + "_MyInterface.as");
    EdtTestUtil.runInEdtAndWait(() -> {
      int offset = myEditor.getCaretModel().getOffset();
      PsiElement source = InjectedLanguageUtil.findElementAtNoCommit(myFile, offset);
      source = PsiTreeUtil.getParentOfType(source, JSFunction.class);
      PsiElement[] functions = new ImplementationSearcher().searchImplementations(source, myEditor, true, true);
      assertEquals(3, functions.length);
      Collection<String> classNames = new ArrayList<>();
      for (PsiElement function : functions) {
        assertEquals("foo", ((JSFunction)function).getName());
        PsiElement clazz = function.getParent();
        if (clazz instanceof JSFile) {
          clazz = ActionScriptResolveUtil.getXmlBackedClass((JSFile)clazz);
        }
        classNames.add(((JSClass)clazz).getName());
      }
      assertTrue(classNames.contains(getTestName(false) + "_B"));
      assertTrue(classNames.contains(getTestName(false) + "_C"));
      assertTrue(classNames.contains(getTestName(false) + "_D"));
    });
  }

  @JSTestOptions(JSTestOption.WithLineMarkers)
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testOverridingMarkersXmlBacked2() {
    doTestFor(true, getTestName(false) + "_MyInterface.as", getTestName(false) + "_A.mxml", getTestName(false) + "_B.mxml");
    EdtTestUtil.runInEdtAndWait(() -> {
      int offset = myEditor.getCaretModel().getOffset();
      PsiElement source = myFile.findElementAt(offset);
      source = PsiTreeUtil.getParentOfType(source, JSFunction.class);
      PsiElement[] functions = new ImplementationSearcher().searchImplementations(source, myEditor, true, true);
      assertEquals(2, functions.length);
      //assertEquals(3, functions.length); IDEADEV-34319
      Collection<String> classNames = new ArrayList<>();
      for (PsiElement function : functions) {
        assertEquals("bar", ((JSFunction)function).getName());
        PsiElement clazz = function.getParent();
        if (clazz instanceof JSFile) {
          clazz = ActionScriptResolveUtil.getXmlBackedClass((JSFile)clazz);
        }
        classNames.add(((JSClass)clazz).getName());
      }
      assertTrue(classNames.contains(getTestName(false) + "_MyInterface"));
      assertTrue(classNames.contains(getTestName(false) + "_A"));
    });
    //assertTrue(classNames.contains(getTestName(false) +"_B")); IDEADEV-34319
  }

  @JSTestOptions({JSTestOption.WithLineMarkers, JSTestOption.AllowAstAccess})
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testOverridingMarkersInlineComponents() {
    doTestFor(true, getTestName(false) + ".mxml");

    ReadAction.runBlocking(() -> {
      int offset = myEditor.getCaretModel().getOffset();
      PsiElement source = InjectedLanguageUtil.findElementAtNoCommit(myFile, offset);
      source = PsiTreeUtil.getParentOfType(source, JSFunction.class);
      Collection<JSClass> classes = JSInheritanceUtil.findDeclaringClasses((JSFunction)source);
      assertEquals(1, classes.size());
      assertEquals("mx.core.UIComponent", classes.iterator().next().getQualifiedName());
      JSFunction baseFunction = classes.iterator().next().findFunctionByName(((JSFunction)source).getName());
      Collection<JSFunction> implementations =
        ReadAction.computeBlocking(() -> JSFunctionsSearch.searchOverridingFunctions(baseFunction, true).findAll());
      assertEquals(2, implementations.size());
    });
  }

  @JSTestOptions({JSTestOption.WithLineMarkers, JSTestOption.AllowAstAccess})
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testOverriddenMarkersInMxml1() {
    doTestFor(true, getTestName(false) + ".mxml", getTestName(false) + "_2.as");
  }

  @JSTestOptions({JSTestOption.WithLineMarkers, JSTestOption.AllowAstAccess})
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testOverriddenMarkersInMxml2() {
    doTestFor(true, getTestName(false) + ".mxml", getTestName(false) + "_2.as");
  }

  @JSTestOptions(JSTestOption.WithLineMarkers)
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testImplicitImplementMarker() {
    doTestFor(true, getTestName(false) + "Interface.as", getTestName(false) + "Base.mxml", getTestName(false) + ".mxml");
  }

  @JSTestOptions({JSTestOption.WithLineMarkers, JSTestOption.WithInfos, JSTestOption.WithSymbolNames, JSTestOption.AllowAstAccess})
  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testFlexWithMockFlexWithLineMarkers() {
    defaultTest();
  }
}
