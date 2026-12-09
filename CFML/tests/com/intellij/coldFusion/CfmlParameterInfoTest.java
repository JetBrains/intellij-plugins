// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package com.intellij.coldFusion;

import com.intellij.coldFusion.UI.editorActions.CfmlParameterInfoHandler;
import com.intellij.coldFusion.model.info.CfmlFunctionDescription;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.testFramework.utils.parameterInfo.MockCreateParameterInfoContext;
import com.intellij.testFramework.utils.parameterInfo.MockParameterInfoUIContext;
import com.intellij.testFramework.utils.parameterInfo.MockUpdateParameterInfoContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/CFML/testData/paramInfo/")
public class CfmlParameterInfoTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false);
  }

  @Test
  public void testScriptFunction() {
    defaultTest("a : int, [b]");
  }

  @Test
  public void testTagFunction() {
    defaultTest("[arg1 : string], arg2 : int");
  }

  @Test
  public void testStandardFunction() {
    defaultTest("array : Array, object : Any");
  }

  private void defaultTest(String s/*, int highlightedParameterIndex*/) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(myTestName + ".cfml");

    ReadAction.runBlocking(() -> {
      CfmlParameterInfoHandler parameterInfoHandler = new CfmlParameterInfoHandler();
      MockCreateParameterInfoContext createContext = new MockCreateParameterInfoContext(myFixture.getEditor(), myFixture.getFile());
      PsiElement elt = parameterInfoHandler.findElementForParameterInfo(createContext);
      assertNotNull(elt);
      parameterInfoHandler.showParameterInfo(elt, createContext);
      Object[] items = createContext.getItemsToShow();
      assertTrue(items != null);
      assertTrue(items.length > 0);
      MockParameterInfoUIContext context = new MockParameterInfoUIContext<>(elt);
      parameterInfoHandler.updateUI((CfmlFunctionDescription)items[0], context);
      assertEquals(s, parameterInfoHandler.getText());

      // index check
      MockUpdateParameterInfoContext updateContext = new MockUpdateParameterInfoContext(myFixture.getEditor(), myFixture.getFile());
      final PsiElement element = parameterInfoHandler.findElementForUpdatingParameterInfo(updateContext);
      parameterInfoHandler.updateParameterInfo(element, updateContext);
      // assertEquals(highlightedParameterIndex, updateContext.getCurrentParameter());
    });
  }
}
