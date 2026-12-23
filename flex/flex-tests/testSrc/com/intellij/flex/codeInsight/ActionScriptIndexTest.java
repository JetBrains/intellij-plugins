// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.codeInsight;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.javascript.flex.index.ActionScriptElementFinder;
import com.intellij.javascript.flex.index.ActionScriptNameIndex;
import com.intellij.lang.javascript.index.JSIndexKeys;
import com.intellij.lang.javascript.index.JavaScriptIndex;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSPsiElementBase;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.resolve.JSClassResolver;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.navigation.ItemPresentation;
import com.intellij.navigation.NavigationItem;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.ProjectScope;
import com.intellij.psi.stubs.StubIndex;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.ArrayUtilRt;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@TestApplication
public class ActionScriptIndexTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testMethodName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    codeInsightFixture.get().setTestDataPath(getTestDataPath());
  }


  private static GlobalSearchScope getCollectScope(boolean includeNonProjectItems, Project project) {
    return includeNonProjectItems ? JSResolveUtil.getJavaScriptSymbolsResolveScope(project) : ProjectScope.getContentScope(project);
  }

  private static boolean isFromSwc(JSQualifiedNamedElement element) {
    return element.getContainingFile().getVirtualFile().getName().endsWith(".swf");
  }

  public static NavigationItem @NotNull [] getSymbolsByName(String name, boolean includeNonProjectItems, Project project) {
    return ReadAction.computeBlocking(() -> {
      GlobalSearchScope scope = getCollectScope(includeNonProjectItems, project);

      final Collection<JSPsiElementBase> symbolNavItems = JSClassResolver.findElementsByNameIncludingImplicit(name, scope, false);
      Collection<JSQualifiedNamedElement> qualified = ActionScriptElementFinder.findElementsByName(name, project, scope);

      for (Iterator<JSQualifiedNamedElement> q = qualified.iterator(); q.hasNext(); ) {
        JSQualifiedNamedElement element = q.next();
        if (!isFromSwc(element)) {
          q.remove();
        }
      }

      symbolNavItems.addAll(qualified);

      return symbolNavItems.toArray(NavigationItem.EMPTY_NAVIGATION_ITEM_ARRAY);
    });
  }

  @Test
  public void testClassSimple() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    doTest("simple", "a");
    final NavigationItem[] symbols = getSymbolsByName("simple", false, myFixture.getProject());
    assertEquals("A, " + PlatformTestUtil.getTestName(testMethodName, false) + ".js2", getLocationString(symbols[0]));
    doTest(true, "A");

    final NavigationItem[] navigationItems = ReadAction.computeBlocking(
      () -> JavaScriptIndex.getInstance(myFixture.getProject()).getFileByName(PlatformTestUtil.getTestName(testMethodName, false) + "." + getExtension(), true));
    assertEquals(1, navigationItems.length);
    assertTrue(navigationItems[0] instanceof JSFile);
  }

  @Test
  public void testPackageWithClass() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    doTest("ZZZ", "simple");
    NavigationItem[] symbols = getSymbolsByName("simple", false, myFixture.getProject());
    assertEquals("aaa.MyPackage.MyClazz, " + PlatformTestUtil.getTestName(testMethodName, false) + ".js2", getLocationString(symbols[0]));
    doTest(true, "MyClazz");
    symbols = ReadAction.computeBlocking(() -> JavaScriptIndex.getInstance(myFixture.getProject()).getClassByName("MyClazz", false));
    assertEquals("(aaa.MyPackage, " + PlatformTestUtil.getTestName(testMethodName, false) + ".js2)", getLocationString(symbols[0]));
  }

  @Test
  public void testClassAndFuncWithQName() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    doTest("simple");
    NavigationItem[] symbols = getSymbolsByName("simple", false, myFixture.getProject());
    assertEquals("(bbb, " + PlatformTestUtil.getTestName(testMethodName, false) + ".js2)", getLocationString(symbols[0]));

    doTest(true, "MyClass");
    symbols = ReadAction.computeBlocking(() -> JavaScriptIndex.getInstance(myFixture.getProject()).getClassByName("MyClass", false));
    assertEquals("(aaa, " + PlatformTestUtil.getTestName(testMethodName, false) + ".js2)", getLocationString(symbols[0]));
  }

  @Test
  public void testNSSimple() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    doTest("var_", "NS", "zzz", "zzz2");
    NavigationItem[] symbols = getSymbolsByName("var_", false, myFixture.getProject());
    assertEquals("Clazz, " + PlatformTestUtil.getTestName(testMethodName, false) + ".js2", getLocationString(symbols[0]));

    symbols = getSymbolsByName("NS", false, myFixture.getProject());
    assertEquals("(" + PlatformTestUtil.getTestName(testMethodName, false) + ".js2)", getLocationString(symbols[0]));

    symbols = getSymbolsByName("zzz2", false, myFixture.getProject());
    assertEquals("Clazz, " + PlatformTestUtil.getTestName(testMethodName, false) + ".js2", getLocationString(symbols[0]));

    doTest(true, "Clazz");
  }

  private void doTest(String... names) {
    doTest(false, names);
  }

  private void doTest(boolean checkClasses, final String... names) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(PlatformTestUtil.getTestName(testMethodName, false) + "." + getExtension());

    final String[] symbolNameArray = getSymbolNames(myFixture.getProject());

    final Set<String> strings = Set.of(symbolNameArray);
    for (String s : names) {
      assertTrue(strings.contains(s), s + " not in index");
      NavigationItem[] navigationItems = getSymbolsByName(s, false, myFixture.getProject());
      if (navigationItems.length > 0) {
        for (NavigationItem navItem : navigationItems) {
          assertTrue(ReadAction.computeBlocking(() -> navItem.canNavigate()));
        }
      }
      else {
        fail("No symbol:" + s);
      }
    }
  }

  private String getExtension() {
    return "js2";
  }

  private static String getLocationString(NavigationItem symbol) {
    return ReadAction.computeBlocking(() -> {
      ItemPresentation presentation = symbol != null ? symbol.getPresentation() : null;
      return presentation != null ? presentation.getLocationString() : null;
    });
  }

  private static String[] getSymbolNames(Project project) {
    return ReadAction.computeBlocking(() -> {
      final Set<String> symbolNames = new HashSet<>();
      symbolNames.addAll(StubIndex.getInstance().getAllKeys(JSIndexKeys.JS_SYMBOL_INDEX_2_KEY, project));
      symbolNames.addAll(StubIndex.getInstance().getAllKeys(ActionScriptNameIndex.KEY, project));
      return ArrayUtilRt.toStringArray(symbolNames);
    });
  }

  private @NotNull String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("/index/");
  }
}
