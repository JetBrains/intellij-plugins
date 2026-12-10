// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.java.glue;

import com.intellij.openapi.application.ReadAction;
import com.intellij.psi.PsiDirectory;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.CollectConsumer;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.jetbrains.plugins.cucumber.java.run.CucumberJavaAllFeaturesInFolderGlueProvider;
import org.jetbrains.plugins.cucumber.java.run.CucumberJavaFeatureGlueProvider;
import org.jetbrains.plugins.cucumber.psi.GherkinFile;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil.RELATED_TEST_DATA_PATH;

@TestApplication
public class CucumberJavaGlueProviderTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber5ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight = cucumberJavaCodeInsightFixture(projectFixture, RELATED_TEST_DATA_PATH);

  @Test
  public void testFeatureGlueCalculation() {
    init();

    GherkinFile featureFile = (GherkinFile)codeInsight.get().getFile();
    CollectConsumer<String> consumer = new CollectConsumer<>();
    ReadAction.runBlocking(() -> new CucumberJavaFeatureGlueProvider(featureFile).calculateGlue(consumer));

    assertThat(consumer.getResult())
      .containsAll(Arrays.asList("cucumber.examples.java.calculator", "test.cucumber.hooks", "test.cucumber.types"));
  }

  @Test
  public void testAllFeaturesInFolderGlueCalculation() {
    init();

    PsiDirectory featuresFolder = ReadAction.computeBlocking(() -> codeInsight.get().getFile().getParent());
    CollectConsumer<String> consumer = new CollectConsumer<>();
    ReadAction.runBlocking(() -> new CucumberJavaAllFeaturesInFolderGlueProvider(featuresFolder).calculateGlue(consumer));

    assertThat(consumer.getResult())
      .containsAll(Arrays.asList("cucumber.examples.java.calculator", "info.cucumber", "test.cucumber.hooks", "test.cucumber.types"));
  }

  private void init() {
    codeInsight.get().copyDirectoryToProject("glue", "");
    codeInsight.get().configureByFile("test.feature");
  }
}
