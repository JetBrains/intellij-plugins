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

import com.intellij.codeInsight.folding.CodeFoldingSettings;
import com.intellij.openapi.project.Project;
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

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/CFML/testData/folding")
public class CfmlFoldingTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false);
  }

  private void doTest() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.testFolding(myFixture.getTestDataPath() + "/" + myTestName + ".test.cfml");
  }

  @Test
  public void testComments() {
    doTest();
  }

  @Test
  public void testMethods() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    boolean oldValue = CodeFoldingSettings.getInstance().COLLAPSE_METHODS;
    CodeFoldingSettings.getInstance().COLLAPSE_METHODS = true;
    myFixture.testFoldingWithCollapseStatus(myFixture.getTestDataPath() + "/" + myTestName + ".test.cfml");
    CodeFoldingSettings.getInstance().COLLAPSE_METHODS = oldValue;
  }

  @Test
  public void testIfSwitchLoop() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.testFoldingWithCollapseStatus(myFixture.getTestDataPath() + "/" + myTestName + ".test.cfml");
  }
}
