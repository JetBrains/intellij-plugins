// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package com.intellij.flex.codeInsight;

import com.intellij.codeInsight.ShowImplementationsTestUtil;
import com.intellij.codeInsight.navigation.GotoTargetHandler;
import com.intellij.flex.FlexTestOption;
import com.intellij.flex.FlexTestOptions;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.flex.util.JSDaemonAnalyzerTestCase;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ContentEntry;
import com.intellij.openapi.roots.ModifiableRootModel;
import com.intellij.openapi.roots.ModuleRootManager;
import com.intellij.openapi.util.ThrowableComputable;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.StandardFileSystems;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.xml.XmlTag;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.ArrayUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.intellij.flex.util.FlexHeavyFixtures.flexHeavyProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class FlexGotoImplementationsTest extends JSDaemonAnalyzerTestCase {
  private static final TestFixture<Project> ourProjectFixture = flexHeavyProjectFixture();

  public FlexGotoImplementationsTest() {
    super(ourProjectFixture);
  }

  private static final String BASE_PATH = "gotoImplementations/";

  private Runnable myAfterCommitRunnable = null;

  @BeforeEach
  void setUp() throws Exception {
    FlexTestUtils.allowFlexVfsRootsFor(getTestRootDisposable(), "");
    myAfterCommitRunnable = null;
  }

  @AfterEach
  void tearDown() throws Exception {
    myAfterCommitRunnable = null;
  }

  @Override
  protected String getBasePath() {
    return BASE_PATH;
  }

  @Override
  protected String getExtension() {
    return "as";
  }

  @NotNull
  @Override
  protected String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("");
  }

  @Override
  protected void setUpJdk() {
    FlexTestUtils.setupFlexSdk(getModule(), getTestName(false), getClass(), getTestRootDisposable());
  }

  @Override
  protected void doCommitModel(@NotNull ModifiableRootModel rootModel) {
    super.doCommitModel(rootModel);
    if (myAfterCommitRunnable != null) {
      myAfterCommitRunnable.run();
    }
  }

  private void doTestForClass(String baseClassQualifiedName, String expected) throws Exception {
    configureByElement(baseClassQualifiedName, null);
    invokeAndCheck(expected);
  }

  private void doTestForMethod(String baseClassQualifiedName, @Nullable String methodName, int inheritors) throws Exception {
    configureByElement(baseClassQualifiedName, methodName);
    StringBuilder expected = new StringBuilder();
    for (int i = 0; i < inheritors; i++) {
      if (expected.length() > 0) expected.append(",");
      expected.append(methodName);
    }
    invokeAndCheck(expected.toString());
  }

  // open editor for a class with specified qname
  private void configureByElement(String classQName, @Nullable String methodName) throws IOException {
    WriteAction.computeAndWait((ThrowableComputable<Object, IOException>)() -> {
      myFile = null;
      myEditor = null;

      final ModuleRootManager rootManager = ModuleRootManager.getInstance(myModule);
      final ModifiableRootModel rootModel = rootManager.getModifiableModel();
      if (clearModelBeforeConfiguring()) {
        rootModel.clear();
      }

      File toDirIO = createTempDirectory();
      VirtualFile toDir =
        StandardFileSystems.local().refreshAndFindFileByPath(toDirIO.getCanonicalPath().replace(File.separatorChar, '/'));

      boolean sourceRootAdded = false;
      if (isAddDirToContentRoot()) {
        // we may need a content root to add a library
        final ContentEntry contentEntry = rootModel.addContentEntry(toDir);
        if (isAddDirToSource()) {
          sourceRootAdded = true;
          contentEntry.addSourceFolder(toDir, false);
        }
      }

      doCommitModel(rootModel);

      if (sourceRootAdded) {
        sourceRootAdded(toDir);
      }
      return null;
    });

    PsiElement navElement = ReadAction.computeBlocking(() -> {
      PsiElement element = JSDialectSpecificHandlersFactory.forLanguage(FlexSupportLoader.ECMA_SCRIPT_L4).getClassResolver()
        .findClassByQName(classQName, GlobalSearchScope.moduleWithDependenciesAndLibrariesScope(getModule()));
      assertTrue(element instanceof JSClass, "Class " + classQName + " not found");

      if (methodName != null) {
        element = ((JSClass)element).findFunctionByName(methodName);
        assertNotNull(element, "Class " + classQName + " has not have method " + methodName);
      }

      return element.getNavigationElement();
    });

    EdtTestUtil.runInEdtAndWait(() -> {
      final VirtualFile virtualFile = navElement.getContainingFile().getVirtualFile();
      setActiveEditor(createEditor(virtualFile));
      myEditor.getCaretModel().moveToOffset(navElement.getTextOffset());
    });
  }

  private void invokeAndCheck(String expected) {
    EdtTestUtil.runInEdtAndWait(() -> {
      GotoTargetHandler.GotoData pair = CodeInsightTestUtil.gotoImplementation(getEditor(), getFile());
      PsiElement base = pair.source;
      PsiElement[] implementations = pair.targets;

      check(expected, implementations);

      PsiElement[] result = ShowImplementationsTestUtil.getImplementations();
      implementations = ArrayUtil.remove(result, base);
      check(expected, implementations);
    });
  }

  private static void check(String expected, PsiElement[] implementations) {
    List<String> strings = new ArrayList<>(implementations.length);
    for (PsiElement element : implementations) {
      // the target for an MXML class is the root tag of the class
      PsiElement target = element instanceof XmlTag tag ? XmlBackedJSClassFactory.getInstance().getXmlBackedClass(tag) : element;
      assertTrue(target instanceof JSNamedElement, "unexpected result item: " + element);
      strings.add(((JSNamedElement)target).getName());
    }

    Collections.sort(strings);
    assertEquals(expected, StringUtil.join(strings, ","));
  }

  @FlexTestOptions({FlexTestOption.WithFlexFacet, FlexTestOption.WithGumboSdk})
  @Test
  public void testClassInheritors() throws Exception {
    addLib();
    doTestForClass("MySkin", "MySkinEx,MySkinEx2");
  }

  @FlexTestOptions({FlexTestOption.WithFlexFacet, FlexTestOption.WithGumboSdk})
  @Test
  public void testClassMethodInheritors() throws Exception {
    addLib();
    doTestForMethod("MySkin", "foo", 2);
  }

  @FlexTestOptions({FlexTestOption.WithFlexFacet, FlexTestOption.WithGumboSdk})
  @Test
  public void testInterfaceInheritors() throws Exception {
    addLib();
    doTestForClass("MyInt", "MyImpl,MyImpl2,MyIntEx");
  }

  @FlexTestOptions({FlexTestOption.WithFlexFacet, FlexTestOption.WithGumboSdk})
  @Test
  public void testIntergaceMethodInheritors() throws Exception {
    addLib();
    doTestForMethod("MyInt", "zz", 2);
  }

  private void addLib() {
    myAfterCommitRunnable =
      () -> FlexTestUtils.addLibrary(myModule, "TestLib", getTestDataPath() + BASE_PATH, "untitled37lib.swc", "untitled37lib.zip", null);
  }
}
