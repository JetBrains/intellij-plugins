// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.java;

import com.intellij.openapi.application.ReadAction;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.Test;

import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.lightJavaProjectOfTestFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
public class CucumberJavaVersionUtilTest {
  private static final LightProjectDescriptor CUCUMBER_1_DESCRIPTOR = CucumberJavaTestUtil.createCucumber1ProjectDescriptor();
  private static final LightProjectDescriptor CUCUMBER_2_DESCRIPTOR = CucumberJavaTestUtil.createCucumber2ProjectDescriptor();
  private static final LightProjectDescriptor CUCUMBER_3_DESCRIPTOR = CucumberJavaTestUtil.createCucumber3ProjectDescriptor();
  private static final LightProjectDescriptor CUCUMBER_4_8_DESCRIPTOR = CucumberJavaTestUtil.createCucumber4_8ProjectDescriptor();

  private final TestFixture<LightJavaProject> projectFixture = lightJavaProjectOfTestFixture(CucumberJavaVersionUtilTest::getProjectDescriptor);
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight = cucumberJavaCodeInsightFixture(projectFixture, "");

  @Test
  public void testCucumber_4_8_VersionDetection() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    assertEquals("4.8", ReadAction.computeBlocking(() -> CucumberJavaVersionUtil.getCucumberCoreVersion(myFixture.getModule(), myFixture.getProject())));
  }

  @Test
  public void testCucumber_3_0_VersionDetection() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    assertEquals("3", ReadAction.computeBlocking(() -> CucumberJavaVersionUtil.getCucumberCoreVersion(myFixture.getModule(), myFixture.getProject())));
  }

  @Test
  public void testCucumber_1_2_VersionDetection() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    assertEquals("1.2", ReadAction.computeBlocking(() -> CucumberJavaVersionUtil.getCucumberCoreVersion(myFixture.getModule(), myFixture.getProject())));
  }

  private static LightProjectDescriptor getProjectDescriptor(String testName) {
    if (testName.contains("3_0")) {
      return CUCUMBER_3_DESCRIPTOR;
    }
    if (testName.contains("2_0")) {
      return CUCUMBER_2_DESCRIPTOR;
    }
    if (testName.contains("1_2")) {
      return CUCUMBER_1_DESCRIPTOR;
    }

    return CUCUMBER_4_8_DESCRIPTOR;
  }
}
