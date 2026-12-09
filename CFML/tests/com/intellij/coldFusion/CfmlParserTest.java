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
public class CfmlParserTest {
  private static final TestFixture<Project> projectFixture = projectFixture();
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), true);
  }

  // public void testInit() throws Throwable {}

  @Test
  public void testDynamicVarName() throws Throwable {
    doTest();
  }

  @Test
  public void testUnaryInc() throws Throwable {
    doTest();
  }

  @Test
  public void testUnclosedCfset() throws Throwable {
    doTest();
  }

  @Test
  public void testRailoCfadminTag() throws Throwable {
    Util.runTestWithLanguageLevel(() -> {
      doTest();
      return null;
    }, CfmlLanguage.RAILO, projectFixture.get());
  }

  @Test
  public void testOpenCloseTag() throws Throwable {
    doTest();
  }

  @Test
  public void testSingleTag() throws Throwable {
    doTest();
  }

  @Test
  public void testExprInAttr() throws Throwable {
    doTest();
  }

  @Test
  public void testNestedSharps() throws Throwable {
    doTest();
  }

  // tests on incorrect input
  @Test
  public void testIunbalanceTags() throws Throwable {
    doTest();
  }

  @Test
  public void testIunbalanceSharps() throws Throwable {
    doTest();
  }

  @Test
  public void testIquotesInSharps() throws Throwable {
    doTest();
  }

  @Test
  public void testIbadToken() throws Throwable {
    doTest();
  }

  @Test
  public void testNonUniqueUnclosedTag() throws Throwable {
    doTest();
  }

  @Test
  public void testCfinvokeTagMightBeSingle() throws Throwable {
    doTest();
  }

  @Test
  public void testParseAssignAsExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testUnquotedConstantAsAttributeValue() throws Throwable {
    doTest();
  }

  @Test
  public void testCfThreadAsInCf9Syntax() throws Throwable {
    doTest();
  }

  @Test
  public void testUnaryNot() throws Throwable {
    doTest();
  }

  @Test
  public void testStructureInsideArrayDef() throws Throwable {
    doTest();
  }

  @Test
  public void testCfZip() throws Throwable {
    doTest();
  }

  @Test
  public void testCfTagWithPrefixWithoutCloseTag() throws Throwable {
    doTest();
  }

  @Test
  public void testNewExpression() throws Throwable {
    doTest();
  }

  @Test
  public void testPowOperator() throws Throwable {
    doTest();
  }

  @Test
  public void testStructureDefinitionAsParameter() throws Throwable {
    doTest();
  }

  @Test
  public void testFinally() throws Throwable {
    doTest();
  }

  @Test
  public void testClosure() throws Throwable {
    doTest();
  }

  @Test
  public void testStructureInStringDefinition() throws Throwable {
    doTest();
  }

  @Test
  public void testArrayDefInArgumentsList() throws Throwable {
    doTest();
  }

  @Test
  public void testCfloop() throws Throwable {
    doTest();
  }

  @Test
  public void testAccessMethodViaArray() throws Throwable {
    doTest();
  }

  @Test
  public void testCreateQueryInstance() throws Throwable {
    doTest();
  }

  @Test
  public void testActions() throws Throwable {
    doTest();
  }

  @Test
  public void testExpressions() throws Throwable {
    doTest();
  }

  @Test
  public void testTransactionInScript() throws Throwable {
    doTest();
  }

  private void doTest() throws IOException {
    Util.doParserTest(myTestName, projectFixture.get(), getDataSubpath());
  }

  protected String getDataSubpath() {
    return CfmlTestUtil.BASE_TEST_DATA_PATH + "/parser/";
  }
}
