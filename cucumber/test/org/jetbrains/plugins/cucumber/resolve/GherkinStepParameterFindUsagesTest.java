// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.resolve;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.usages.Usage;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashSet;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.testNameFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/cucumber/testData/refactoring")
public class GherkinStepParameterFindUsagesTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private final TestFixture<String> testNameFixture = testNameFixture();

  @Test
  public void testFindUsages() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.copyDirectoryToProject(testNameFixture.get(), "");
    String[] usages = myFixture.testFindUsagesUsingAction("test.feature").stream().map(Usage::toString).toArray(String[]::new);
    assertEquals(4, usages.length);
    String[] expectedUsages = new String[]{
      "",
      "4|Given| there are <|start|> and <|start|> cucumbers",
      "5|Given| there are <|start|> cucumbers",
      "6|Given| there are <|start|> cucumbers",
    };
    assertEquals(new LinkedHashSet<>(Arrays.asList(expectedUsages)), new LinkedHashSet<>(Arrays.asList(usages)));
  }
}
