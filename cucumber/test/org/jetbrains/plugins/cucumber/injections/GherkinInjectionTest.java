// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.injections;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.plugins.cucumber.psi.GherkinLanguage;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
public class GherkinInjectionTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);

  @Test
  public void testJsonInjection() {
    doTest(
      """
        Feature: test
          Scenario: test
            Given test step
            ""\"json
              {"abc":<caret>  "def"}
            ""\"""",
      true
    );
  }

  @Test
  public void testYamlInjection() {
    doTest(
      """
        Feature: test
          Scenario: test
            Given test step
            ""\"xml
              <tag><caret></tag>
            ""\"""",
      true
    );
  }

  @Test
  public void testSimplePystring() {
    doTest(
      """
        Feature: test
          Scenario: test
            Given test step
            ""\"
              <tag><caret></tag>
            ""\"""",
      false
    );
  }

  private void doTest(@NotNull String text, boolean injectionExpected) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText("test.feature", text);
    boolean isGherkin = ReadAction.computeBlocking(() -> {
      PsiElement element = myFixture.getFile().findElementAt(myFixture.getCaretOffset());
      return element.getLanguage().equals(GherkinLanguage.INSTANCE);
    });

    assertEquals(!injectionExpected, isGherkin);
  }
}
