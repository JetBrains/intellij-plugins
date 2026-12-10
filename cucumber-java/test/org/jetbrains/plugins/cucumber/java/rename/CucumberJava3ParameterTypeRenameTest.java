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

/// @see CucumberJavaParameterTypeReference
@TestApplication
public class CucumberJava3ParameterTypeRenameTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber3ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "renameParameterType/parameterTypeRename_3");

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
}
