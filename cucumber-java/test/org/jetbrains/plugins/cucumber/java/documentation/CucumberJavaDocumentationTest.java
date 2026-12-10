// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.java.documentation;

import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaProject;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.backend.documentation.impl.ImplKt.computeHtmlDocBlocking;
import static com.intellij.testFramework.fixtures.LightJavaFixturesKt.lightJavaProjectFixture;
import static org.jetbrains.plugins.cucumber.java.CucumberJavaFixtures.cucumberJavaCodeInsightFixture;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that Quick Documentation (Ctrl+Q) shows Javadoc from Java step definitions
 * when invoked on Gherkin steps.
 */
@TestApplication
public class CucumberJavaDocumentationTest {
  private static final TestFixture<LightJavaProject> projectFixture =
    lightJavaProjectFixture(CucumberJavaTestUtil.createCucumber7ProjectDescriptor());
  private final TestFixture<LightJavaCodeInsightTestFixture> codeInsight =
    cucumberJavaCodeInsightFixture(projectFixture, CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "documentation");

  /// Test for IDEA-383824.
  @Test
  public void testSimpleStep() {
    LightJavaCodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.copyDirectoryToProject(myFixture.getTestName(true), "");
    myFixture.configureByFile("test.feature");

    String html = computeHtmlDocBlocking(myFixture.getEditor(), myFixture.getFile());
    assertNotNull(html, "Documentation HTML should not be null");
    assertTrue(html.contains("This step logs in a user"), "Documentation should contain the Javadoc description");
  }
}
