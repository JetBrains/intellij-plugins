// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.java.injection;

import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.openapi.application.ReadAction;
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.ParsingTestFixture;
import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.DebugUtil;
import com.intellij.testFramework.IdeaTestUtil;
import com.intellij.testFramework.fixtures.DefaultLightProjectDescriptor;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

// When no version of cucumber-jvm can be determined, ensure that injections are performed as if on the latest cucumber-jvm version. 
@TestApplication
public class CucumberJavaDefaultVersionInjectionTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(new DefaultLightProjectDescriptor(IdeaTestUtil::getMockJdk11));
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "injection/injection_7");

  private void doTest() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myFixture.configureByFile("Steps.java");
    ParsingTestFixture.doCheckResult(myFixture.getTestDataPath(), myFixture.getTestName(true) + "/Steps.txt",
                                     ReadAction.computeBlocking(() -> toParseTreeText(myFixture.getFile())));
  }

  private @NotNull String toParseTreeText(PsiFile file) {
    return DebugUtil.psiToString(file, true, false, (psiElement, consumer) -> {
      InjectedLanguageManager.getInstance(codeInsight.get().getProject()).enumerate(psiElement, (injectedPsi, places) -> {
        consumer.consume(injectedPsi);
      });
    });
  }

  @Test
  public void testRegexInjection() {
    doTest();
  }
}
