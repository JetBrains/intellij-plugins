/*
 * Copyright 2000-2013 JetBrains s.r.o.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.intellij.coldFusion;

import com.intellij.coldFusion.model.CfmlLanguage;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.io.IOException;

import static com.intellij.testFramework.junit5.fixture.FixturesKt.projectFixture;

/**
 * Created by Lera Nikolaenko
 */
@TestApplication
public class CfscriptParserTest {
  private static final TestFixture<Project> projectFixture = projectFixture();
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), true);
  }
  @Test
  public void testSimpleStatement() throws Throwable {
    doTest();
  }

  @Test
  public void testTwoSimpleStatements() throws Throwable {
    doTest();
  }

  @Test
  public void testIfExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testIfElseExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testIfElseNestedExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testWhileExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testSwitchExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testActionExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testActionSaveContentExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testDefaultAttribute() throws Throwable {
    doTest();
  }

  @Test
  public void testAttributesInFunctionDefinition() throws Throwable {
    doTest();
  }

  @Test
  public void testAttributesInProperty() throws Throwable {
    doTest();
  }

  @Test
  public void testNewExpressionInReturn() throws Throwable {
    doTest();
  }

  @Test
  public void testStructArrayAsReferenceExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testEmptyOneLineComment() throws Throwable {
    doTest();
  }

  @Test
  public void testOneLineComment() throws Throwable {
    doTest();
  }

  @Test
  public void testMultiLineComment() throws Throwable {
    doTest();
  }

  @Test
  public void testInvalidDivisionOperator() throws Throwable {
    doTest();
  }

  @Test
  public void testCfml_24_try_bug() throws Throwable {
    doTest();
  }

  @Test
  public void testDotBracesConstruction() throws Throwable {
    doTest();
  }

  @Test
  public void testCfsetTag() throws Throwable {
    doTest();
  }

  @Test
  public void testBraceStructure() throws Throwable {
    doTest();
  }

  @Test
  public void testOldFunctionSyntax() throws Throwable {
    doTest();
  }

  @Test
  public void testNewComponentSyntax() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testNewComponentSyntax11() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testNewInitAsReturnStatement() throws Throwable {
    doTest();
  }

  @Test
  public void testDefaultFunctionNameInCf8() throws Throwable {
    Util.runTestWithLanguageLevel(() -> {
      doTest();
      return null;
    }, CfmlLanguage.CF8, projectFixture.get());
  }

  @Test
  public void testDefaultFunctionName() throws Throwable {
    doTest();
  }

  @Test
  public void testNewFunctionSyntax1() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testNewFunctionSyntax2() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testNewFunctionSyntax3() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testNewFunctionSyntax4() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testComponentAsReturnType() throws Throwable {
    doTest();
  }

  @Test
  public void testParameterAttributes() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testDefineComponentWithoutTag() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testAllowImportsBeforeComponentDecl() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testConsequentCaseLabels() throws Throwable {
    doTest("");
  }

  @Test
  public void testMultipleStatementsInCase() throws Throwable {
    doTest("");
  }

  @Test
  public void testInfiniteCycleWhileCaseParsing() throws Throwable {
    this.
    doTest("");
  }

  @Test
  public void testCreateStructWithQuotedLValue() throws Throwable {
    this.doTest("");
  }

  @Test
  public void testDefaultValueInFunctionDefinition() throws Throwable {
    this.doTest("");
  }

  @Test
  public void testTernaryOperator() throws Throwable {
    doTest("");
  }

  @Test
  public void testAbort() throws Throwable {
    doTest("");
  }

  @Test
  public void testAbortAttributeInProperty() throws Throwable {
    doTest("");
  }

  @Test
  public void testPropertyAsVariable() throws Throwable {
    doTest("");
  }

  @Test
  public void testDefineInterfaceCaseInsensitive() throws Throwable {
    doTest("/newSyntax");
  }

  @Test
  public void testInclude() throws Throwable { doTest(); }
  @Test
  public void testPageencoding() throws Throwable { doTest(); }
  @Test
  public void testForInWithVar() throws Throwable { doTest(); }
  @Test
  public void testConcateq() throws Throwable { doTest(); }
  @Test
  public void testImplicitArrayOrStruct() throws Throwable { doTest(); }

  @Test
  public void testForInWithArray() throws Throwable {
    doTest();
  }

  @Test
  public void testForInWithField() throws Throwable {
    doTest();
  }

  @Test
  public void testStruct_cf10() throws Throwable {
    doTest();
  }

  @Test
  public void testElvis_cf11() throws Throwable {
    doTest();
  }

  private void doTest() throws IOException {
    doTest("");
  }

  /**
   * @param relatedPath - "/directory"
   */
  private void doTest(String relatedPath) throws IOException {
    Util.doParserTest(myTestName, projectFixture.get(), getDataSubpath() + relatedPath + "/");
  }

  protected String getDataSubpath() {
    return CfmlTestUtil.BASE_TEST_DATA_PATH + "/cfscript/parser";
  }
}
