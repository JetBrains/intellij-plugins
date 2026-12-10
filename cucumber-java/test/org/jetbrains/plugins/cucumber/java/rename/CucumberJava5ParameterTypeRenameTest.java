// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.java.rename;

import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.jetbrains.plugins.cucumber.java.steps.reference.CucumberJavaParameterTypeReference;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;

/// [cucumber-jvm](https://github.com/cucumber/cucumber-jvm) had major changes to package names in v5.0.0
/// ([learn more](https://github.com/cucumber/cucumber-jvm/blob/main/release-notes/v5.0.0.md#new-package-structure)).
///
/// @see CucumberJavaParameterTypeReference
@TestApplication
public class CucumberJava5ParameterTypeRenameTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber5ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "renameParameterType/parameterTypeRename_5");

  private void doTest(String newName) {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true) + "/before", "");
    myFixture.configureByFile("Steps.java");
    myFixture.testHighlighting("Steps.java"); // ensure everything is resolved

    EdtTestUtil.runInEdtAndWait(() -> myFixture.renameElementAtCaretUsingHandler(newName));

    myFixture.checkResultByFile("Steps.java", myFixture.getTestName(true) + "/after/Steps.java", false);
  }

  @Test
  public void testDefinedWithTypeRegistry() {
    doTest("new-iso-value");
  }

  @Test
  public void testDefinedWithAnnotation() {
    doTest("newMoodName");
  }

  @Test
  public void testDefinedWithAnnotationNameAttribute() {
    doTest("newMoodName");
  }
}
