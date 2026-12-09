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

import com.intellij.coldFusion.UI.inspections.CfmlReferenceInspection;
import com.intellij.coldFusion.model.CfmlLanguage;
import com.intellij.openapi.project.Project;
import com.intellij.platform.testFramework.core.FileComparisonFailedError;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/CFML/testData/highlighter")
public class CfmlHighlighterTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), true);
  }

  protected void doTest() {
    codeInsightFixture.get().testHighlighting(true, false, true, Util.getInputDataFileName(myTestName));
  }

  @Test
  public void testHighlightCfmlMixedWithJavascript() {
    doTest();
  }

  @Test
  public void testHighlightCfml10Tags() {
    codeInsightFixture.get().enableInspections(new CfmlReferenceInspection());
    doTest();
  }

  @Test
  public void testHighlightCfml11Tags() throws Exception {
    codeInsightFixture.get().enableInspections(new CfmlReferenceInspection());
    Util.runTestWithLanguageLevel(() -> {
      doTest();
      return null;
    }, CfmlLanguage.CF11, codeInsightFixture.get().getProject());
  }

  @Test
  public void testSyntaxError() {
    codeInsightFixture.get().enableInspections(new CfmlReferenceInspection());
    doTest();
  }

  @Test
  public void testAssertion() {
    codeInsightFixture.get().enableInspections(new CfmlReferenceInspection());
    doTest();
  }

  @Test
  public void testAssertion2() {
    codeInsightFixture.get().enableInspections(new CfmlReferenceInspection());
    doTest();
  }

  @Test
  public void testCfthreadScriptSyntax() {
    codeInsightFixture.get().testHighlighting(false, false, false, Util.getInputDataFileName(myTestName));

  }

  @Test
  public void testCfthreadScriptSyntaxError() {
    try {
      codeInsightFixture.get().testHighlighting(false, false, false, Util.getInputDataFileName(myTestName));
    } catch (FileComparisonFailedError exception) {
      assertTrue(exception.getMessage().contains("{ or ; expected"));
    }
  }
}
