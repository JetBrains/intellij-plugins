// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.java.rename;

import com.intellij.openapi.application.PathManager;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.roots.ContentEntry;
import com.intellij.openapi.roots.ModifiableRootModel;
import com.intellij.project.IntelliJProjectConfiguration;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.TestLoggerFactory;
import com.intellij.testFramework.fixtures.DefaultLightProjectDescriptor;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import java.util.Objects;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil.attachCucumberExpressionsLibrary;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Verify that we correctly detect and handle an attempt to rename a step definition which is in a not-writable file.
/// Such a step definition likely comes from an external JAR.
@TestApplication
public class CucumberJavaNotWritableStepRenameTest {
  private static final String BASE_PATH = CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "renameStep";

  private static final TestFixture<LightJavaProject> projectFixture = lightJavaProjectFixture(createProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight = cucumberJavaCodeInsightFixture(projectFixture, BASE_PATH);

  private static LightProjectDescriptor createProjectDescriptor() {
    return new DefaultLightProjectDescriptor() {
      @Override
      public void configureModule(@NotNull Module module, @NotNull ModifiableRootModel model, @NotNull ContentEntry contentEntry) {
        IntelliJProjectConfiguration.LibraryRoots libraryRoots =
          IntelliJProjectConfiguration.getModuleLibrary("intellij.cucumber.java.tests", "cucumber-core-5.5");
        PsiTestUtil.addProjectLibrary(model, "my-cucumber-core", libraryRoots.getClassesPaths());

        libraryRoots = IntelliJProjectConfiguration.getModuleLibrary("intellij.cucumber.java.tests", "cucumber-java-5.5");
        PsiTestUtil.addProjectLibrary(model, "my-cucumber-java", libraryRoots.getClassesPaths());

        attachCucumberExpressionsLibrary(model);

        PsiTestUtil.addLibrary(model, "stepsJarWhoseNameDoesNotActuallyMatter", PathManager.getHomePath() + BASE_PATH + "/notWritableStep/before",
                               "steps-1.0.0.jar");
      }
    };
  }

  @Test
  public void testNotWritableStep() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true) + "/before", "");
    myFixture.configureByFile("test.feature");
    Throwable error = null;
    try {
      EdtTestUtil.runInEdtAndWait(() -> myFixture.renameElementAtCaretUsingHandler("newName"));
    }
    catch (Throwable e) {
      error = e;
    }
    while (error instanceof TestLoggerFactory.TestLoggerAssertionError && error.getCause() != null) {
      error = error.getCause();
    }
    assertNotNull(error, "RuntimeException must have been thrown, but the computation completed successfully instead");
    assertInstanceOf(RuntimeException.class, error);
    String errorMessage = Objects.requireNonNullElse(error.getMessage(), "");
    assertTrue(errorMessage.startsWith("com.intellij.util.IncorrectOperationException: File containing the step definition at "));
    assertTrue(errorMessage.contains("testData/renameStep/notWritableStep/before/steps-1.0.0.jar!/org/example/ExternalSteps.class "),
               "mentions path of the file that is not writable"
    );
    assertTrue(errorMessage.endsWith(" cannot be modified."));
  }
}
