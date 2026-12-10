// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.java.run;

import com.intellij.execution.Location;
import com.intellij.execution.PsiLocation;
import com.intellij.execution.actions.ConfigurationContext;
import com.intellij.execution.configurations.CompositeParameterTargetedValue;
import com.intellij.execution.configurations.ConfigurationFactory;
import com.intellij.execution.configurations.JavaCommandLineState;
import com.intellij.execution.configurations.ParameterTargetValuePart;
import com.intellij.execution.executors.DefaultRunExecutor;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.intellij.execution.runners.ExecutionEnvironmentBuilder;
import com.intellij.ide.DataManager;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.util.Ref;
import com.intellij.psi.PsiDirectory;
import com.intellij.psi.PsiElement;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.TestApplicationManager;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.TestDataProvider;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.TimeoutUtil;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class CucumberJavaRunConfigurationTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber2ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "run");

  @TempDir
  private Path tempDir;

  @Test
  public void testScenarioOutlineNameFilter() {
    doTest("^a few cukes$");
  }

  @Test
  public void testScenarioOutlineWithPatternNameFilter() {
    doTest("^a .* few cukes$");
  }

  @Test
  public void testDoNotCreateRunConfigurationOnFoldersWithoutFeatureFiles() {
    doFolderTest(false);
  }

  @Test
  public void testCreateRunConfigurationOnFoldersWithFeatureFiles() {
    doFolderTest(true);
  }

  @Test
  public void testProgramArguments() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.configureByText("test.feature", "Fea<caret>ture: test");

    CucumberJavaRunConfiguration runConfiguration = createTemplateConfiguration();
    runConfiguration.setProgramParameters("--plugin pretty");
    CucumberJavaFeatureRunConfigurationProducer producer = new CucumberJavaFeatureRunConfigurationProducer();
    ConfigurationContext configurationContext = getConfigurationContext();

    ReadAction.runBlocking(() -> {
      PsiElement elementAtCaret = myFixture.getFile().findElementAt(myFixture.getCaretOffset());
      producer.setupConfigurationFromContext(runConfiguration, configurationContext, new Ref<>(elementAtCaret));
    });

    String parameters = runConfiguration.getProgramParameters();
    assertNotNull(parameters);
    assertTrue(parameters.contains("--plugin pretty"));
    assertFalse(parameters.contains("org.jetbrains.plugins.cucumber.java.run.CucumberJvm"));
  }

  @Test
  public void testProgramArgumentEscaping() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.configureByText("test.feature", """
      Feature: Quoting
      
        Scenario<caret> Outline: Check the "Some Policy Name" rule for case <case>
          Given a step
          Examples:
            | case |
            | one  |
      """);
    CucumberJavaRunConfiguration runConfiguration = createTemplateConfiguration();
    runConfiguration.setProgramParameters("--plugin teamcity");
    CucumberJavaFeatureRunConfigurationProducer producer = new CucumberJavaScenarioRunConfigurationProducer();
    ConfigurationContext configurationContext = getConfigurationContext();
    ReadAction.runBlocking(() -> {
      PsiElement elementAtCaret = myFixture.getFile().findElementAt(myFixture.getCaretOffset());
      producer.setupConfigurationFromContext(runConfiguration, configurationContext, new Ref<>(elementAtCaret));
    });

    assertEquals("--plugin teamcity --name \"^Check the \\\"Some Policy Name\\\" rule for case .*$\"",
                 runConfiguration.getProgramParameters());
  }

  @Test
  public void testGlueCalculationIsCanceledByWriteAction() throws Exception {
    CucumberJavaRunConfiguration runConfiguration = createTemplateConfiguration();
    CountDownLatch firstAttemptStarted = new CountDownLatch(1);
    AtomicInteger attempts = new AtomicInteger();
    runConfiguration.setGlueProvider(consumer -> {
      if (attempts.incrementAndGet() == 1) {
        firstAttemptStarted.countDown();
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(10);
        while (System.currentTimeMillis() < deadline) {
          ProgressManager.checkCanceled();
          TimeoutUtil.sleep(10);
        }
        consumer.accept("not.canceled");
      }
      else {
        consumer.accept("restarted");
      }
    });

    Future<String> glue = ApplicationManager.getApplication().executeOnPooledThread(runConfiguration::getGlue);
    assertTrue(firstAttemptStarted.await(10, TimeUnit.SECONDS));
    EdtTestUtil.runInEdtAndWait(() -> WriteAction.run(() -> {}));

    assertEquals("restarted", PlatformTestUtil.waitForFuture(glue, TimeUnit.SECONDS.toMillis(20)));
    assertEquals(2, attempts.get());
  }

  @Test
  public void testFeatureFilePathIsMappedToTarget() throws Exception {
    Path featureFile = Files.createTempFile(tempDir, "test", ".feature");
    CucumberJavaRunConfiguration runConfiguration = createTemplateConfiguration();
    runConfiguration.setModule(codeInsight.get().getModule());
    runConfiguration.setMainClassName("io.cucumber.core.cli.Main");
    runConfiguration.setGlue("");
    runConfiguration.setFilePath(featureFile.toString());

    ExecutionEnvironment environment =
      ExecutionEnvironmentBuilder.create(DefaultRunExecutor.getRunExecutorInstance(), runConfiguration).build();
    JavaCommandLineState state = (JavaCommandLineState)runConfiguration.getState(environment.getExecutor(), environment);
    List<CompositeParameterTargetedValue> parameters = state.getJavaParameters().getProgramParametersList().getTargetedList();

    CompositeParameterTargetedValue featurePath = parameters.get(parameters.size() - 1);
    assertEquals(featureFile.toString(), featurePath.getLocalValue());
    assertTrue(ContainerUtil.exists(featurePath.getParts(), part -> part instanceof ParameterTargetValuePart.Path), featurePath.toString());
  }

  private void doTest(@Nullable String expectedFilter) {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myFixture.configureByFile("test.feature");

    CucumberJavaRunConfiguration runConfiguration = createTemplateConfiguration();
    ConfigurationContext configurationContext = getConfigurationContext();

    CucumberJavaScenarioRunConfigurationProducer producer = new CucumberJavaScenarioRunConfigurationProducer();
    boolean isSetUp = ReadAction.computeBlocking(() -> {
      PsiElement elementAtCaret = myFixture.getFile().findElementAt(myFixture.getCaretOffset());
      return producer.setupConfigurationFromContext(runConfiguration, configurationContext, new Ref<>(elementAtCaret));
    });
    assertTrue(isSetUp);

    assertEquals(expectedFilter, runConfiguration.getNameFilter());
  }

  private void doFolderTest(boolean isRunConfigurationExpected) {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myFixture.configureByFile("StepDefs.java");

    CucumberJavaRunConfiguration rc = createTemplateConfiguration();

    PsiDirectory psiDirectory = ReadAction.computeBlocking(() -> myFixture.getFile().getParent());
    Location<PsiDirectory> location = new PsiLocation<>(psiDirectory);
    ConfigurationContext configurationContext = ConfigurationContext.createEmptyContextForLocation(location);

    CucumberJavaAllFeaturesInFolderRunConfigurationProducer producer = new CucumberJavaAllFeaturesInFolderRunConfigurationProducer();
    assertEquals(isRunConfigurationExpected, ReadAction.computeBlocking(
      () -> producer.setupConfigurationFromContext(rc, configurationContext, new Ref<>(psiDirectory))));
  }

  private @NotNull CucumberJavaRunConfiguration createTemplateConfiguration() {
    ConfigurationFactory configurationFactory = CucumberJavaRunConfigurationType.getInstance().getConfigurationFactories()[0];
    return new CucumberJavaRunConfiguration("", codeInsight.get().getProject(), configurationFactory);
  }

  private @NotNull ConfigurationContext getConfigurationContext() {
    return ReadAction.computeBlocking(() -> {
      DataContext dataContext = DataManager.getInstance().getDataContext(codeInsight.get().getEditor().getComponent());
      return ConfigurationContext.getFromContext(dataContext, ActionPlaces.UNKNOWN);
    });
  }

  @BeforeEach
  public void setUp() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    TestApplicationManager.getInstance().setDataProvider(new TestDataProvider(myFixture.getProject()) {
      @Override
      public Object getData(@NotNull @NonNls String dataId) {
        if (PlatformCoreDataKeys.MODULE.is(dataId)) {
          return myFixture.getModule();
        }
        return super.getData(dataId);
      }
    });
  }
}
