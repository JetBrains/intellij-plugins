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

import com.intellij.codeInsight.generation.surroundWith.SurroundWithHandler;
import com.intellij.coldFusion.UI.editorActions.surroundWith.CfmlSharpSurrounder;
import com.intellij.coldFusion.model.CfmlLanguage;
import com.intellij.lang.LanguageSurrounders;
import com.intellij.lang.surroundWith.SurroundDescriptor;
import com.intellij.lang.surroundWith.Surrounder;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.util.ArrayList;
import java.util.List;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/CFML/testData/surroundWith")
public class CfmlSurroundWithTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), true);
  }


  @Test
  public void testSurroundSelectionWithSharps() {
    doTest(new CfmlSharpSurrounder());
  }

  @Test
  public void testSurroundSelectionWithSharpsOfCompositeElement() {
    doTest(new CfmlSharpSurrounder());
  }

  @Test
  public void testSurroundSelectionWithSharpsInStringText() {
    doTest(new CfmlSharpSurrounder());
  }

  @Test
  public void testSurroundSelectionWithSharpsNoSurround() {
    doTestNoSurround();
  }

  @Test
  public void testSurroundSelectionWithSharpsNoSurround2() {
    doTestNoSurround();
  }

  @Test
  public void testSurroundSelectionWithSharpsOfFunctionArgument() {
    doTest(new CfmlSharpSurrounder());
  }

  @Test
  public void testSurroundSelectionWithSharpsOfFunctionCall() {
    doTest(new CfmlSharpSurrounder());
  }

  @Test
  public void testSurroundSelectionWithSharpsInHtmlTag() {
    doTest(new CfmlSharpSurrounder());
  }

  @Test
  public void testSurroundSelectionWithSharpsInCfoutput() {
    doTest(new CfmlSharpSurrounder());
  }

  private void doTest(final Surrounder surrounder) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(Util.getInputDataFileName(myTestName));
    EdtTestUtil.runInEdtAndWait(() -> SurroundWithHandler.invoke(myFixture.getProject(), myFixture.getEditor(), myFixture.getFile(), surrounder));
    myFixture.checkResultByFile(Util.getExpectedDataFileName(myTestName));
  }

  private void doTestNoSurround() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(Util.getInputDataFileName(myTestName));
    List<SurroundDescriptor> surroundDescriptors = new ArrayList<>();
    surroundDescriptors.addAll(LanguageSurrounders.INSTANCE.allForLanguage(CfmlLanguage.INSTANCE));
    for (SurroundDescriptor descriptor : surroundDescriptors) {
      ReadAction.runBlocking(() -> {
        assertEquals(descriptor
                       .getElementsToSurround(myFixture.getFile(), myFixture.getEditor().getSelectionModel().getSelectionStart(),
                                              myFixture.getEditor().getSelectionModel().getSelectionEnd()), PsiElement.EMPTY_ARRAY);
      });
    }
  }
}
