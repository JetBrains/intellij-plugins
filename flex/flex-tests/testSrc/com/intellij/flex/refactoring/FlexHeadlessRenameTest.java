// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.javascript.flex.FlexRenameHandler;
import com.intellij.lang.javascript.flex.FlexModuleType;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.refactoring.rename.HeadlessRenameProcessor;
import com.intellij.refactoring.rename.HeadlessRenamePsiElementProcessor;
import com.intellij.refactoring.rename.HeadlessRenameResult;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class FlexHeadlessRenameTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture(FlexModuleType.MODULE_TYPE_ID);
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);

  @BeforeEach
  void setUp(TestInfo testInfo) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    FlexTestUtils.allowFlexVfsRootsFor(myFixture.getTestRootDisposable(), "");
    FlexTestUtils.setupFlexSdk(myFixture.getModule(), PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false),
                               getClass(), myFixture.getTestRootDisposable());
  }

  @Test
  public void testOverrideRenamesTheSuperMethod() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText("OverrideRenamesTheSuperMethod.js2", """
      package xxx {
        class YYY extends yyy.XXX {
          public override function te<caret>st() {
            if (false) test();
            var a:yyy.XXX
            a.test()
            this.test()
          }
        }
      }

      class YYY2 extends yyy.XXX {
          public function test() {
              super.test();
          }
      }

      package yyy {
        public class XXX {
          public function test() {
            if (true) test()
          }
        }
      }""");
    JSFunction override = ReadAction.computeBlocking(
      () -> PsiTreeUtil.getParentOfType(myFixture.getFile().findElementAt(myFixture.getCaretOffset()), JSFunction.class));
    assertNotNull(override);
    assertInstanceOf(FlexRenameHandler.class, ReadAction.computeBlocking(() -> HeadlessRenamePsiElementProcessor.processorOf(override)));

    HeadlessRenameResult result = performRename(override, "test2");

    assertInstanceOf(HeadlessRenameResult.Applied.class, result);
    myFixture.checkResult("""
      package xxx {
        class YYY extends yyy.XXX {
          public override function test2() {
            if (false) test2();
            var a:yyy.XXX
            a.test2()
            this.test2()
          }
        }
      }

      class YYY2 extends yyy.XXX {
          public function test2() {
              super.test2();
          }
      }

      package yyy {
        public class XXX {
          public function test2() {
            if (true) test2()
          }
        }
      }""");
  }

  private HeadlessRenameResult performRename(PsiElement element, String newName) {
    HeadlessRenameResult planned = ReadAction.computeBlocking(() -> HeadlessRenameProcessor.analyze(projectFixture.get(), element, newName));
    HeadlessRenameResult.Planned plan = assertInstanceOf(HeadlessRenameResult.Planned.class, planned);
    return EdtTestUtil.runInEdtAndGet(() -> plan.getPlan().apply());
  }
}
