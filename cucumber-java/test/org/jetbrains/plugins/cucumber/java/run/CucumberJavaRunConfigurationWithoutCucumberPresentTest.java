// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.java.run;

import com.intellij.execution.PsiLocation;
import com.intellij.execution.actions.ConfigurationContext;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Ref;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertFalse;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/cucumber-java/testData/run")
public class CucumberJavaRunConfigurationWithoutCucumberPresentTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsight = sharedCodeInsightFixture(projectFixture);

  @Test
  public void testDoNotCreateRunConfigurationWithoutCucumberLibrariesPresentInProject() {
    CodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject("doNotCreateRunConfigurationWithoutCucumberLibrariesPresentInProject", "");
    myFixture.configureByFile("StepDefs.java");

    var runConfiguration = createTemplateConfiguration();
    var psiDirectory = ReadAction.computeBlocking(() -> myFixture.getFile().getParent());
    var location = new PsiLocation<>(psiDirectory);
    var configurationContext = ConfigurationContext.createEmptyContextForLocation(location);
    var producer = new CucumberJavaAllFeaturesInFolderRunConfigurationProducer();

    assertFalse(ReadAction.computeBlocking(() -> producer.setupConfigurationFromContext(runConfiguration, configurationContext, new Ref<>(psiDirectory))),
                "CucumberJavaRunConfiguration was not supposed to be produced, but it did!");
  }

  @NotNull
  private CucumberJavaRunConfiguration createTemplateConfiguration() {
    var configurationFactory = CucumberJavaRunConfigurationType.getInstance().getConfigurationFactories()[0];
    return new CucumberJavaRunConfiguration("", codeInsight.get().getProject(), configurationFactory);
  }
}
