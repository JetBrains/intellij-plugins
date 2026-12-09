// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.codeInsight;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.htmlInspections.RequiredAttributesInspection;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.lang.javascript.JSTestUtils;
import com.intellij.lang.javascript.inspections.JSDeprecatedSymbolsInspection;
import com.intellij.lang.javascript.inspections.JSUndeclaredVariableInspection;
import com.intellij.lang.javascript.inspections.JSUnresolvedReferenceInspection;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.util.Collection;
import java.util.List;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
public class ActionScriptIndexLoadSaveTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);


  @BeforeEach
  void setUp(TestInfo testInfo) throws Exception {
    codeInsightFixture.get().setTestDataPath(getTestDataPath());
    JSTestUtils.configureRecursionAssertions(getClass(), PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false),
                                             codeInsightFixture.get().getTestRootDisposable());
  }

  private void runSingleTest(String @NotNull ... fileNames) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.enableInspections(new RequiredAttributesInspection(),
                                new JSUnresolvedReferenceInspection(),
                                new JSUndeclaredVariableInspection(),
                                new JSDeprecatedSymbolsInspection()
                                );
    JSTestUtils.initJSIndexes(myFixture.getProject());

    myFixture.configureByFiles(fileNames);

    final Collection<HighlightInfo> collection = myFixture.doHighlighting(HighlightSeverity.WEAK_WARNING);

    JSResolveUtil.clearResolveCaches(myFixture.getFile());
    List<HighlightInfo> actual = myFixture.doHighlighting(HighlightSeverity.WEAK_WARNING);
    assertEquals(collection.size(), actual.size());
  }

  @Test
  public final void testSimpleJs2() {
    runSingleTest("Simple.js2");
  }

  private String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("/loadsave/");
  }
}
