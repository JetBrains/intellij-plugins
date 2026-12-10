// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.java;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.util.ThrowableComputable;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiManager;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.IndexingTestUtil;
import com.intellij.testFramework.PerformanceUnitTest;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.StressTestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.tools.ide.metrics.benchmark.Benchmark;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.plugins.cucumber.inspections.CucumberStepInspection;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.junit.jupiter.api.Assertions.assertFalse;

@NotNullByDefault
@PerformanceUnitTest
@StressTestApplication
public class CucumberJavaResolvePerformanceTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber7ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "performance");

  @Test
  public void testVeryLargeNumberOfStepDefinitionsAnnotationStyle() throws IOException {
    doTest();
  }

  @Test
  public void testVeryLargeNumberOfStepDefinitionsLambdaStyle() throws IOException {
    doTest();
  }

  /// This performance test measures how much time the following scenario takes.
  ///
  /// ### Scenario
  ///
  /// The user has a project containing Gherkin feature files, with steps implemented in Java.
  ///
  /// 1. The user opens a feature file.
  ///
  /// _Now, the IDE resolves step definitions. Unresolved step is highlighted._
  ///
  /// 2. The user edits a step in the feature file, causing a previously resolved step to become unresolved.
  ///
  /// _Now the IDE has to resolve the newly edited step again and highlight it (since it is now unresolved)._
  ///
  /// 3. The user sees that the step they edited is now unresolved (because it is highlighted).
  private void doTest() throws IOException {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.enableInspections(new CucumberStepInspection());
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myFixture.configureByFile("test.feature");

    VirtualFile templateFile = myFixture.findFileInTempDir("StepsTemplate.java");
    String stepDefinitionTemplate = new String(templateFile.contentsToByteArray(), StandardCharsets.UTF_8);

    // One write action and one index wait for all files. On disk, addFileToProject waits for the indexes after each file.
    WriteCommandAction.runWriteCommandAction(myFixture.getProject(), (ThrowableComputable<Void, IOException>)() -> {
      for (int i = 0; i < 10_000; i++) {
        myFixture.getTempDirFixture().createFile(String.format("steps/Steps%d.java", i), stepDefinitionTemplate.replace("NUM", String.valueOf(i)));
      }
      return null;
    });
    IndexingTestUtil.waitUntilIndexesAreReady(myFixture.getProject());

    Benchmark.newBenchmark(myFixture.getTestName(false), () -> EdtTestUtil.runInEdtAndWait(() -> {
        myFixture.doHighlighting();
        myFixture.type(" --- oops now this step will be unresolved ---");
        List<HighlightInfo> highlightInfos = myFixture.doHighlighting();
        assertFalse(highlightInfos.isEmpty());
      }))
      .setup(() -> EdtTestUtil.runInEdtAndWait(() -> PsiManager.getInstance(myFixture.getProject()).dropPsiCaches()))
      .start();
  }
}
