// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.java.search;

import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.usages.Usage;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
public class CucumberJavaFindUsagesTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber7ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "search");

  @Test
  public void testStepUsages() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    String[] usages = myFixture.testFindUsagesUsingAction("Steps.java").stream().map(Usage::toString).toArray(String[]::new);
    assertEquals(3, usages.length);
    String[] expectedUsages = new String[]{
      "4|Given| |I am happy",
      "6|Then| |I am happy",
      "9|Given| |I am happy",
    };
    assertThat(usages).containsExactlyInAnyOrder(expectedUsages);
  }

  @Test
  public void testStepUsagesJava8() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    String[] usages = myFixture.testFindUsagesUsingAction("Steps.java").stream().map(Usage::toString).toArray(String[]::new);
    assertEquals(3, usages.length);
    String[] expectedUsages = new String[]{
      "4|Given| |I am happy",
      "6|Then| |I am happy",
      "9|Given| |I am happy"
    };
    assertThat(usages).containsExactlyInAnyOrder(expectedUsages);
  }

  @Test
  public void testParameterTypeUsages() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    String[] usages = myFixture.testFindUsagesUsingAction("Steps.java").stream().map(Usage::toString).toArray(String[]::new);
    assertEquals(4, usages.length);
    String[] expectedUsages = new String[]{
      "", // Quirk of our usage format: this element is empty because there are 2 usages on line 23
      "15|Given(|\"the day before yesterday is {|isoDate|}\"|, (Object date) -> {",
      "19|@And(|\"today is {|isoDate|}\"|)",
      "23|@And(|\"yesterday was {|isoDate|}, before was {|isoDate|}\"|)",
    };
    assertThat(usages).containsExactlyInAnyOrder(expectedUsages);
  }
}
