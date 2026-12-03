// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.refactoring;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.refactoring.rename.RenameUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.config.psi.TfElementGenerator;
import org.intellij.terraform.hcl.psi.HCLBlock;
import org.intellij.terraform.hil.psi.ILElementGenerator;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.fail;

@TestApplication
public class TfRenameRefactoringTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);

  @Test
  public void testNewIdentifierNames() throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final TfElementGenerator generator = new TfElementGenerator(myFixture.getProject());
    final PsiElement element = ReadAction.computeBlocking(() -> generator.createIdentifier("origin"));

    doTestNameValidness(element, "origin", true);
    doTestNameValidness(element, "with-hyphen", true);
    doTestNameValidness(element, "with_underscore", true);
    doTestNameValidness(element, "_with_leading_underscore", true);

    doTestNameValidness(element, "with.dot", false);
    doTestNameValidness(element, "with*star", false);
    doTestNameValidness(element, "0a", false);
    doTestNameValidness(element, "*", false);
  }

  @Test
  public void testNewStringLiteralsNames() throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final TfElementGenerator generator = new TfElementGenerator(myFixture.getProject());
    final PsiElement element = ReadAction.computeBlocking(() -> generator.createStringLiteral("origin", '\"'));

    doTestNameValidness(element, "origin", true);
    doTestNameValidness(element, "with-hyphen", true);
    doTestNameValidness(element, "with*star", true);
    doTestNameValidness(element, "with.dot", true);
    doTestNameValidness(element, "with_underscore", true);
    doTestNameValidness(element, "_with_leading_underscore", true);

    doTestNameValidness(element, "0a", true);
    doTestNameValidness(element, "*", true);

    doTestNameValidness(element, "with\"quote", false);
    doTestNameValidness(element, "with'different'quote", true);
  }

  @Test
  public void testNewILVariableNames() throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final ILElementGenerator generator = new ILElementGenerator(myFixture.getProject());
    final PsiElement element = ReadAction.computeBlocking(() -> generator.createILVariable("origin"));

    doTestNameValidness(element, "origin", true);
    doTestNameValidness(element, "with-hyphen", true);
    doTestNameValidness(element, "with*star", true);
    doTestNameValidness(element, "with_underscore", true);
    doTestNameValidness(element, "_with_leading_underscore", true);
    doTestNameValidness(element, "0a", true);

    doTestNameValidness(element, "with.dot", false);
    doTestNameValidness(element, "*", false);
  }

  @Test
  public void testNewTerraformResourceNames() throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final TfElementGenerator generator = new TfElementGenerator(myFixture.getProject());
    com.intellij.psi.PsiFile file = ReadAction.computeBlocking(() -> generator.createDummyFile("resource null_resource \"name\" {}"));
    HCLBlock element = (HCLBlock) file.getFirstChild();

    doTestNameValidness(element, "origin", true);
    doTestNameValidness(element, "with-hyphen", true);
    doTestNameValidness(element, "with_underscore", true);
    doTestNameValidness(element, "_with_leading_underscore", true);

    doTestNameValidness(element, "0a", false);
    doTestNameValidness(element, "-with-leading-hyphen", false);
    doTestNameValidness(element, "with*star", false);
    doTestNameValidness(element, "with\"quote", false);
    doTestNameValidness(element, "with'quote", false);
    doTestNameValidness(element, "with.dot", false);
    doTestNameValidness(element, "*", false);
  }

  private static void doTestNameValidness(PsiElement element, String newName, boolean valid) {
    final boolean actual = ReadAction.computeBlocking(() -> RenameUtil.isValidName(element.getProject(), element, newName));
    if (actual != valid) {
      if (valid) {
        fail("Name \"" + newName + "\" expected to be valid");
      } else {
        fail("Name \"" + newName + "\" expected to be invalid");
      }
    }
  }
}
