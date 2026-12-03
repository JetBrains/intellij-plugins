// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.hil;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.TfTestUtils;
import org.intellij.terraform.config.refactoring.IntroduceVariableFixture;
import org.intellij.terraform.hil.psi.ILExpression;
import org.intellij.terraform.hil.refactoring.ILIntroduceVariableHandler;
import org.intellij.terraform.hil.refactoring.IntroduceOperation;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.intellij.terraform.config.refactoring.IntroduceVariableFixtureKt.introduceVariableFixture;

@TestApplication
public class ILIntroduceVariableRefactoringTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<IntroduceVariableFixture<ILExpression>> introduceVariable =
    introduceVariableFixture(projectFixture,
                             TfTestUtils.getTestDataPath() + "/hil/refactoring/extract/variable",
                             () -> new ILIntroduceVariableHandler(),
                             (project, editor, file, name) -> new IntroduceOperation(project, editor, file, name));

  @Test
  public void testStringExpressionSimple() throws Exception {
    introduceVariable.get().doTest();
  }
}
