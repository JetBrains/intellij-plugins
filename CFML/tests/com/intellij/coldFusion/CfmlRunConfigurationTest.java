// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package com.intellij.coldFusion;

import com.intellij.coldFusion.UI.runner.CfmlRunConfiguration;
import com.intellij.coldFusion.UI.runner.CfmlRunConfigurationType;
import com.intellij.execution.RunManager;
import com.intellij.execution.RunnerAndConfigurationSettings;
import com.intellij.execution.actions.ConfigurationContext;
import com.intellij.execution.actions.ConfigurationFromContext;
import com.intellij.execution.actions.RunConfigurationProducer;
import com.intellij.execution.configurations.RunConfiguration;
import com.intellij.execution.lineMarker.ExecutorAction;
import com.intellij.ide.DataManager;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class CfmlRunConfigurationTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private static final String WWWROOT_SRC = "wwwroot/src/";
  private PsiFile indexCfm;
  private PsiFile index2Cfm;

  @BeforeEach
  void setUp() throws Exception {
    indexCfm = createCfmPsiFile("index.cfm");
    index2Cfm = createCfmPsiFile("index2.cfm");
  }

  @Test
  public void testDefaultRunConfiguration() {
    final CfmlRunConfiguration configuration = getDefaultCfmlRunConfiguration();
    final String url = configuration.getRunnerParameters().getUrl();
    assertThat(url).startsWith("http://localhost:8500/");
    assertThat(url).doesNotStartWith("http://localhost:8500//");
  }

  public CfmlRunConfiguration getDefaultCfmlRunConfiguration() {
    Project project = codeInsightFixture.get().getProject();
    Editor editor = openCfmFileInEditor(indexCfm);
    Presentation presentation = getPresentationForRunAction();
    assert editor != null;
    List<ConfigurationFromContext> configs = EdtTestUtil.runInEdtAndGet(() -> {
      DataContext dataContext = DataManager.getInstance().getDataContext(editor.getComponent());

      assertThat(presentation.getText()).isEqualTo("Run 'index.cfm'");
      ConfigurationContext configurationContext = ConfigurationContext.getFromContext(dataContext, ActionPlaces.UNKNOWN);
      List<ConfigurationFromContext> result = new ArrayList<>();
      for (RunConfigurationProducer<?> producer : RunConfigurationProducer.getProducers(project)) {
        ConfigurationFromContext configurationFromContext = producer.createConfigurationFromContext(configurationContext);
        if (configurationFromContext != null) {
          result.add(configurationFromContext);
        }
      }
      return result;
    });

    List<ConfigurationFromContext> cfmlRunContextConfigurations = ContainerUtil.filter(configs, context -> context.getConfiguration() instanceof CfmlRunConfiguration);
    assertThat(cfmlRunContextConfigurations).hasSize(1);
    final RunConfiguration configuration = cfmlRunContextConfigurations.get(0).getConfiguration();
    assertNotNull(configuration);
    assertInstanceOf(CfmlRunConfiguration.class, configuration);
    return (CfmlRunConfiguration)configuration;
  }

  public void generateNonDefaultRunConfiguration() {
    CfmlRunConfiguration clonedConfiguration = (CfmlRunConfiguration)getDefaultCfmlRunConfiguration().clone();
    clonedConfiguration.getRunnerParameters().setUrl("http://4.4.4.4/src/index.cfm");
    RunManager runManager = RunManager.getInstance(codeInsightFixture.get().getProject());
    RunnerAndConfigurationSettings runnerAndConfigurationSettings = runManager.createConfiguration(clonedConfiguration, CfmlRunConfigurationType.getInstance().getConfigurationFactories()[0]);
    runManager.addConfiguration(runnerAndConfigurationSettings);
  }

  private static CfmlRunConfiguration getContextRunConfiguration(Editor editor){
    return EdtTestUtil.runInEdtAndGet(() -> {
      DataContext dataContext = DataManager.getInstance().getDataContext(editor.getComponent());
      ConfigurationContext configurationContext = ConfigurationContext.getFromContext(dataContext, ActionPlaces.UNKNOWN);

      // this block emulates RunContextAction.perform()
      RunnerAndConfigurationSettings configuration = configurationContext.findExisting();
      if (configuration == null) {
        configuration = configurationContext.getConfiguration();
        if (configuration == null) {
          return null;
        }
        configurationContext.getRunManager().setTemporaryConfiguration(configuration);
      }
      //end of the emulated block
      return (CfmlRunConfiguration)configuration.getConfiguration();
    });
  }

  @Test
  public void testNonDefaultRunConfiguration() {
    generateNonDefaultRunConfiguration();
    Editor editor = codeInsightFixture.get().getEditor();
    CfmlRunConfiguration cfmlConfig = getContextRunConfiguration(editor);
    assert cfmlConfig != null;
    assertEquals("http://4.4.4.4/src/index.cfm", cfmlConfig.getRunnerParameters().getUrl());
  }


  @Test
  public void testCreateContextRunConfiguration() {
    generateNonDefaultRunConfiguration();
    final Editor editor = openCfmFileInEditor(index2Cfm);
    final CfmlRunConfiguration configuration = getContextRunConfiguration(editor);
    assert configuration != null;
    assertEquals("http://localhost:8500/src/index2.cfm", configuration.getRunnerParameters().getUrl());
    assertEquals("index2.cfm", configuration.getName());
  }

  public PsiFile createCfmPsiFile(String filename) throws IOException {
    String filePath = getDataPath() + filename;
    try (FileInputStream fileInputStream = new FileInputStream(filePath)) {
      String testText = StringUtil.convertLineSeparators(FileUtil.loadTextAndClose(fileInputStream));
      return codeInsightFixture.get().addFileToProject(WWWROOT_SRC + filename, testText);
    }
    catch (FileNotFoundException fnfe) {
      fnfe.printStackTrace();
    }
    return null;
  }

  @Nullable
  public Editor openCfmFileInEditor(PsiFile cfmFile) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    EdtTestUtil.runInEdtAndWait(() -> myFixture.openFileInEditor(cfmFile.getVirtualFile()));
    final Editor editor = myFixture.getEditor();
    EdtTestUtil.runInEdtAndWait(() -> myFixture.openFileInEditor(cfmFile.getVirtualFile()));
    return editor;
  }

  public Presentation getPresentationForRunAction() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    return EdtTestUtil.runInEdtAndGet(() -> {
      AnAction runAction = ExecutorAction.getActionList().get(0);
      AnActionEvent e = AnActionEvent.createFromDataContext(ActionPlaces.EDITOR_POPUP, null, DataManager.getInstance().getDataContext(myFixture.getEditor().getComponent()));
      runAction.update(e);
      return e.getPresentation();
    });
  }

  protected String getDataPath() {
    return CfmlTestUtil.BASE_TEST_DATA_PATH + "/runconfig/";
  }
}
