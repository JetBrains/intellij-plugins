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

import com.intellij.codeInsight.TargetElementUtil;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.markup.RangeHighlighter;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/CFML/testData/usagesHighlighter")
public class CfmlUsagesHighlighterTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), true);
  }

  private RangeHighlighter[] getUsages() {
    return EdtTestUtil.runInEdtAndGet(() -> codeInsightFixture.get().testHighlightUsages(Util.getInputDataFileName(myTestName)));
  }

  @Test
  public void testFunctionArguments() {
    assertEquals(3, getUsages().length);
  }

  @Test
  public void testFunctionUsages() {
    assertEquals(3, getUsages().length);
  }

  @Test
  public void testFunctionUsagesFromString() {
    assertEquals(3, getUsages().length);
  }

  @Test
  public void testHighlightVariablesByFunctionScope() {
    assertEquals(3 + 1, getUsages().length); // definition counts twice
  }

  @Test
  public void testFindUsagesFromDefinitionInString() {
    assertEquals(3, getUsages().length);
  }

  @Test
  public void testFromNamedAttribute() {
    assertEquals(2, getUsages().length);
  }

  @Test
  public void testHighlightVariableFromDefeinition() {
    assertEquals(2 + 1, getUsages().length); // definition counts twice
  }

  @Test
  public void testScriptFunctionUsages() {
    assertEquals(4, getUsages().length);
  }

  @Test
  public void testHighlightFromScopedVariableInComments() {
    assertEquals(3, getUsages().length);
  }

  @Test
  public void testIncorrectAttributeName() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(Util.getInputDataFileName(myTestName));
    myFixture.checkHighlighting();
    ReadAction.runBlocking(() -> TargetElementUtil.getInstance()
      .findTargetElement(myFixture.getEditor(), TargetElementUtil.ELEMENT_NAME_ACCEPTED, myFixture.getCaretOffset()));
  }

  @Test
  public void testIncorrectAttributeNameInArgumentTag() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(Util.getInputDataFileName(myTestName));
    myFixture.checkHighlighting();
    ReadAction.runBlocking(() -> TargetElementUtil.getInstance()
      .findTargetElement(myFixture.getEditor(), TargetElementUtil.ELEMENT_NAME_ACCEPTED, myFixture.getCaretOffset()));
  }
}
