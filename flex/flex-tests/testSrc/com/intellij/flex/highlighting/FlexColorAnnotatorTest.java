// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package com.intellij.flex.highlighting;

import com.intellij.codeInsight.daemon.GutterMark;
import com.intellij.flex.FlexTestOption;
import com.intellij.flex.FlexTestOptions;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.javascript.flex.mxml.FlexMxmlColorAnnotator;
import com.intellij.lang.javascript.flex.FlexModuleType;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.ui.ColorIcon;
import com.intellij.util.ui.EmptyIcon;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.lang.javascript.JSTestFixtures.jsProjectFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.codeInsightModuleFixture;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@TestApplication
public class FlexColorAnnotatorTest {
  private static final TestFixture<Project> projectFixture = jsProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = codeInsightModuleFixture(projectFixture, FlexModuleType.MODULE_TYPE_ID);
  private String testMethodName;

  @BeforeEach
  void setUp(TestInfo testInfo) throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    FlexTestUtils.allowFlexVfsRootsFor(myFixture.getTestRootDisposable(), "");

    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    FlexTestUtils.setupFlexSdk(myFixture.getModule(), PlatformTestUtil.getTestName(testMethodName, false), getClass(), myFixture.getTestRootDisposable());
    myFixture.setTestDataPath(FlexTestUtils.getTestDataPath("flex_color_gutter"));
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testHighlighting() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(PlatformTestUtil.getTestName(testMethodName, false) + ".mxml");
    myFixture.checkHighlighting();
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testGutter1() {
    FlexMxmlColorAnnotator.MyRenderer renderer = findAppropriateRenderer("mxml");
    assertInstanceOf(ColorIcon.class, renderer.getIcon());
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testGutter2() {
    FlexMxmlColorAnnotator.MyRenderer renderer = findAppropriateRenderer("mxml");
    assertInstanceOf(ColorIcon.class, renderer.getIcon());
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testGutter3() {
    FlexMxmlColorAnnotator.MyRenderer renderer = findAppropriateRenderer("mxml");
    assertInstanceOf(EmptyIcon.class, renderer.getIcon());
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  public void testGutter4() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    GutterMark r = myFixture.findGutter(PlatformTestUtil.getTestName(testMethodName, false) + '.' + "css");
    assertNotNull(r);
    assertInstanceOf(ColorIcon.class, r.getIcon());
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  public void testGutter5() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    GutterMark r = myFixture.findGutter(PlatformTestUtil.getTestName(testMethodName, false) + '.' + "css");
    assertNotNull(r);
    assertInstanceOf(ColorIcon.class, r.getIcon());
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testGutter6() {
    FlexMxmlColorAnnotator.MyRenderer renderer = findAppropriateRenderer("mxml");
    assertInstanceOf(ColorIcon.class, renderer.getIcon());
  }

  @Test
  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  public void testIdea94474() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    GutterMark r = myFixture.findGutter(PlatformTestUtil.getTestName(testMethodName, false) + '.' + "css");
    assertNull(r);
  }

  @NotNull
  private FlexMxmlColorAnnotator.MyRenderer findAppropriateRenderer(String extension) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    GutterMark r = myFixture.findGutter(PlatformTestUtil.getTestName(testMethodName, false) + '.' + extension);
    assertNotNull(r);
    assertInstanceOf(FlexMxmlColorAnnotator.MyRenderer.class, r);
    return (FlexMxmlColorAnnotator.MyRenderer)r;
  }
}
