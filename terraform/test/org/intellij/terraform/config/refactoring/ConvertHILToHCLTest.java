// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.refactoring;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.config.TerraformFileType;
import org.intellij.terraform.hcl.psi.HCLExpression;
import org.intellij.terraform.hcl.psi.HCLObject;
import org.intellij.terraform.hcl.psi.HCLProperty;
import org.intellij.terraform.hcl.psi.HCLStringLiteral;
import org.intellij.terraform.hil.inspection.HILConvertToHCLInspection;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class ConvertHILToHCLTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);

  protected void doTest(String input, String expected) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    PsiFile file = myFixture.configureByText(TerraformFileType.INSTANCE, "a=\"" + input + "\"");
    HCLProperty property = (HCLProperty) file.getFirstChild();
    assertNotNull(property);
    HCLStringLiteral literal = (HCLStringLiteral) property.getValue();
    assertNotNull(literal);
    HCLExpression value = ReadAction.computeBlocking(() -> HILConvertToHCLInspection.ConvertToHCLFix.getReplacementValue(myFixture.getProject(), literal));
    ReadAction.runBlocking(() -> assertEquals(expected, value.getText()));
  }

  @Test
  public void testSimpleSum() {
    doTest("${a+b}", "a+b");
  }

  @Test
  public void testSelectNumberFromList() {
    doTest("${outer.list.0.inner}", "outer.list[0].inner");
  }

  @Test
  public void testSelectSplatFromList() {
    doTest("${google_compute_instance.main.*.name}", "google_compute_instance.main.*.name");
  }

  @Test
  public void testListIndexing() {
    doTest("${google_compute_instance.main.name[count.index]}", "google_compute_instance.main.name[count.index]");
  }

  @Test
  public void testTemplate() {
    doTest("Hello, %{ if var.name != \"\"}${var.name}%{else}unnamed%{endif}!", "\"Hello, %{ if var.name != \"\"}${var.name}%{else}unnamed%{endif}!\"");
  }

  @Test
  public void testNotTemplate() {
    doTest("Hello, %%{ if var.name != \"\"}${var.name}", "\"Hello, %%{ if var.name != \"\"}\" + var.name");
  }

  @Test
  public void testPropertyKeyWithReference() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    String input = "a = { \"${var.foo}\": \"bar\" }";
    PsiFile file = myFixture.configureByText(TerraformFileType.INSTANCE, input);
    HCLProperty p1 = (HCLProperty)file.getFirstChild();
    assertNotNull(p1);
    HCLObject object = (HCLObject)p1.getValue();
    assertNotNull(object);
    HCLProperty property = object.getPropertyList().iterator().next();
    assertNotNull(property);
    HCLStringLiteral literal = (HCLStringLiteral)property.getNameElement();
    assertNotNull(literal);
    HCLExpression value = ReadAction.computeBlocking(() -> HILConvertToHCLInspection.ConvertToHCLFix.getReplacementValue(myFixture.getProject(), literal));
    ReadAction.runBlocking(() -> assertEquals("(var.foo)", value.getText()));
  }
}
