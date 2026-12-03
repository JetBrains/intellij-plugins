// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.hil;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiFileFactory;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.config.model.HclType;
import org.intellij.terraform.config.model.Types;
import org.intellij.terraform.hil.psi.ILExpression;
import org.intellij.terraform.hil.psi.TypeCachedValueProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.junit5.fixture.FixturesKt.projectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class HILTypesResolvingTest {
  private static final TestFixture<Project> projectFixture = projectFixture();


  @Test
  public void testExpressionHolder() throws Exception {
    doTypeResolveTest("${}", Types.INSTANCE.getAny());
    doTypeResolveTest("${1}", Types.INSTANCE.getNumber());
    doTypeResolveTest("${\"text\"}", Types.INSTANCE.getString());
  }

  @Test
  public void testSimpleLiterals() throws Exception {
    doTypeResolveTest("1", Types.INSTANCE.getNumber());
    doTypeResolveTest("1.0", Types.INSTANCE.getNumber());
    doTypeResolveTest("true", Types.INSTANCE.getBoolean());
    doTypeResolveTest("false", Types.INSTANCE.getBoolean());
    doTypeResolveTest("\"\"", Types.INSTANCE.getString());
    doTypeResolveTest("\"string\"", Types.INSTANCE.getString());
  }

  @Test
  public void testUnaryExpression() throws Exception {
    doTypeResolveTest("!true", Types.INSTANCE.getBoolean());
    doTypeResolveTest("!false", Types.INSTANCE.getBoolean());
    doTypeResolveTest("!!true", Types.INSTANCE.getBoolean());
    doTypeResolveTest("!!false", Types.INSTANCE.getBoolean());

    doTypeResolveTest("-1", Types.INSTANCE.getNumber());
    doTypeResolveTest("+1", Types.INSTANCE.getNumber());
    // TODO: Should we allow that: ?
    doTypeResolveTest("--1", Types.INSTANCE.getNumber());
    doTypeResolveTest("++1", Types.INSTANCE.getNumber());

    // Unfinished
    doTypeResolveTest("true || ", Types.INSTANCE.getBoolean());
  }

  @Test
  public void testBinaryLogicalExpression() throws Exception {
    doTypeResolveTest("true || false", Types.INSTANCE.getBoolean());
    doTypeResolveTest("true && true", Types.INSTANCE.getBoolean());

    // Unfinished
    doTypeResolveTest("true || ", Types.INSTANCE.getBoolean());
  }

  @Test
  public void testBinaryArithmeticalExpression() throws Exception {
    doTypeResolveTest("1 + 1", Types.INSTANCE.getNumber());
    doTypeResolveTest("1 - 1", Types.INSTANCE.getNumber());
    doTypeResolveTest("5 * 2", Types.INSTANCE.getNumber());
    doTypeResolveTest("10 / 2", Types.INSTANCE.getNumber());
    doTypeResolveTest("10 % 5", Types.INSTANCE.getNumber());
    doTypeResolveTest("1 + 1.0", Types.INSTANCE.getNumber());
    doTypeResolveTest("1 - 1.0", Types.INSTANCE.getNumber());
    doTypeResolveTest("5 * 2.0", Types.INSTANCE.getNumber());
    doTypeResolveTest("10 / 2.0", Types.INSTANCE.getNumber());

    doTypeResolveTest("1 + 1 * 2", Types.INSTANCE.getNumber());

    // Unfinished
    doTypeResolveTest("1 + ", Types.INSTANCE.getNumber());
  }

  @Test
  public void testBinaryNumericalCompareExpression() throws Exception {
    doTypeResolveTest("1 < 2", Types.INSTANCE.getBoolean());
    doTypeResolveTest("1 > 2", Types.INSTANCE.getBoolean());
    doTypeResolveTest("1 <= 2", Types.INSTANCE.getBoolean());
    doTypeResolveTest("1 >= 2", Types.INSTANCE.getBoolean());

    // Unfinished
    doTypeResolveTest("1 >= ", Types.INSTANCE.getBoolean());
  }

  @Test
  public void testBinaryEqualsExpression() throws Exception {
    doTypeResolveTest("1 == 1", Types.INSTANCE.getBoolean());
    doTypeResolveTest("1 != 2", Types.INSTANCE.getBoolean());
    doTypeResolveTest("true == false", Types.INSTANCE.getBoolean());
    doTypeResolveTest("true != false", Types.INSTANCE.getBoolean());
    doTypeResolveTest("1 == \"1\"", Types.INSTANCE.getBoolean());
    doTypeResolveTest("1 != \"1\"", Types.INSTANCE.getBoolean());
    doTypeResolveTest("\"1\" == \"1\"", Types.INSTANCE.getBoolean());
    doTypeResolveTest("\"1\" != \"2\"", Types.INSTANCE.getBoolean());

    // Unfinished
    doTypeResolveTest("1 == ", Types.INSTANCE.getBoolean());
  }

  @Test
  public void testConditionalExpression() throws Exception {
    doTypeResolveTest("true?true:false", Types.INSTANCE.getBoolean());
    doTypeResolveTest("true?1:2", Types.INSTANCE.getNumber());
    doTypeResolveTest("true?\"1\":\"2\"", Types.INSTANCE.getString());

    // Weird type conversion:
    doTypeResolveTest("true?1:\"2\"", Types.INSTANCE.getNumber()); // False converted to type of true
    doTypeResolveTest("true?\"1\":2", Types.INSTANCE.getNumber()); // True converted to type of false since true type is string

    // Unfinished
    doTypeResolveTest("true?:", null);
    doTypeResolveTest("true?1:", Types.INSTANCE.getNumber());
    doTypeResolveTest("true?:1", Types.INSTANCE.getNumber());
  }

  @Test
  public void testParenthesesAroundSimpleExpressions() throws Exception {
    doTypeResolveTest("()", Types.INSTANCE.getAny());
    doTypeResolveTest("(\"\")", Types.INSTANCE.getString());
    doTypeResolveTest("(1)", Types.INSTANCE.getNumber());
    doTypeResolveTest("(true)", Types.INSTANCE.getBoolean());
  }

  @Test
  public void testParenthesesAroundComplexExpressions() throws Exception {
    doTypeResolveTest("(1 + 1)", Types.INSTANCE.getNumber());
    doTypeResolveTest("(1 == 1)", Types.INSTANCE.getBoolean());
    doTypeResolveTest("(true || false)", Types.INSTANCE.getBoolean());
  }

  private void doTypeResolveTest(@NotNull String text, @Nullable final HclType expected) {
    if (!text.startsWith("${") && !text.endsWith("}")) {
      text = "${" + text + "}";
    }
    final String fileText = text;
    ReadAction.runBlocking(() -> {
      final PsiFile psiFile = PsiFileFactory.getInstance(projectFixture.get()).createFileFromText("a.hil", HILFileType.INSTANCE, fileText);
      assertEquals(HILLanguage.INSTANCE, psiFile.getLanguage());
      PsiElement root = psiFile.getFirstChild();
      assertNotNull(root);
      assertInstanceOf(ILExpression.class, root);
      HclType type = TypeCachedValueProvider.Companion.getType((ILExpression)root);
      assertEquals(type, expected);
    });
  }
}
