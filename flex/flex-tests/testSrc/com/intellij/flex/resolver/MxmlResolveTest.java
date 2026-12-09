// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.resolver;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.psi.impl.JSOffsetBasedImplicitElement;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiReference;
import com.intellij.psi.impl.source.xml.XmlTokenImpl;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class MxmlResolveTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testMethodName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    codeInsightFixture.get().setTestDataPath(getTestDataPath());
  }


  private @NotNull String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("/resolve");
  }

  @Test
  public void testMxmlTags() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    // IDEA-139549
    final PsiReference reference = myFixture.getReferenceAtCaretPosition(PlatformTestUtil.getTestName(testMethodName, false) + ".mxml");
    ReadAction.runBlocking(() -> {
      final PsiElement resolve = reference.resolve();
      assertTrue(resolve instanceof JSOffsetBasedImplicitElement);
      assertTrue(((JSOffsetBasedImplicitElement)resolve).canNavigate());
      final PsiElement elementAtOffset = ((JSOffsetBasedImplicitElement)resolve).getElementAtOffset();
      assertInstanceOf(XmlTokenImpl.class, elementAtOffset);
      assertEquals("id=\"list\"", elementAtOffset.getParent().getParent().getText());
    });
  }
}
