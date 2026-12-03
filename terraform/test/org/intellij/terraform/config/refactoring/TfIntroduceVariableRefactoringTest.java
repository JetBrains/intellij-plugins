// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.refactoring;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.TfTestUtils;
import org.intellij.terraform.hcl.psi.HCLElement;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.intellij.terraform.config.refactoring.IntroduceVariableFixtureKt.introduceVariableFixture;

@TestApplication
public class TfIntroduceVariableRefactoringTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<IntroduceVariableFixture<HCLElement>> introduceVariable =
    introduceVariableFixture(projectFixture,
                             TfTestUtils.getTestDataPath() + "/terraform/refactoring/extract/variable",
                             () -> new TfIntroduceVariableHandler(),
                             (project, editor, file, name) -> new IntroduceOperation(project, editor, file, name));

  @Test
  public void testStringExpressionSimple() throws Exception {
    introduceVariable.get().doTest();
  }

  @Test
  public void testStringExpressionAll() throws Exception {
    introduceVariable.get().doTest(true);
  }

  @Test
  public void testStringExpressionAllAutodetect() throws Exception {
    introduceVariable.get().doTest(true, null);
  }

  @Test
  public void testStringExpressionCaret() throws Exception {
    introduceVariable.get().doTest();
  }

}
