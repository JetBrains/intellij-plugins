// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config;

import com.intellij.openapi.actionSystem.IdeActions;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.TfTestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.io.File;
import java.io.IOException;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@TestApplication
public class HCLStatementMoverTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testMethodName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    codeInsightFixture.get().setTestDataPath(getTestDataPath());
  }

  private String getTestDataPath() {
    return TfTestUtils.getTestDataPath() + "/terraform/mover";
  }

  private void both() throws IOException {
    doTest(true, true);
  }

  private void up() throws IOException {
    doTest(true, false);
  }

  private void down() throws IOException {
    doTest(false, true);
  }

  private void doTest(boolean up, boolean down) throws IOException {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final String testName = PlatformTestUtil.getTestName(testMethodName, false);

    File source = new File(getTestDataPath() + "/" + testName + ".tf");
    if (!source.exists()) {
      assertTrue(source.createNewFile());
      fail("No source file exist, created");
    }

    if (up) {
      String expectedFile = testName + ".after_up.tf";
      File check = new File(getTestDataPath() + "/" + expectedFile);
      if (!check.exists()) {
        FileUtil.copy(source, check);
        fail("No check file exist, copied from base one");
      }

      myFixture.configureByFile(testName + ".tf");
      myFixture.performEditorAction(IdeActions.ACTION_MOVE_STATEMENT_UP_ACTION);
      myFixture.checkResultByFile(expectedFile, true);
    }

    if (down) {
      String expectedFile = testName + ".after_down.tf";
      File check = new File(getTestDataPath() + "/" + expectedFile);
      if (!check.exists()) {
        FileUtil.copy(source, check);
        fail("No check file exist, copied from base one");
      }
      if (up) {
        EdtTestUtil.runInEdtAndWait(() -> FileDocumentManager.getInstance().reloadFromDisk(myFixture.getDocument(myFixture.getFile())));
      }
      myFixture.configureByFile(testName + ".tf");
      myFixture.performEditorAction(IdeActions.ACTION_MOVE_STATEMENT_DOWN_ACTION);
      myFixture.checkResultByFile(expectedFile, true);
    }
  }


  @Test
  public void testSimpleProperty() throws Exception {
    both();
  }

  @Test
  public void testSimpleBlock() throws Exception {
    both();
  }

  @Test
  public void testVariableBlocks() throws Exception {
    both();
  }

  @Test
  public void testPropertiesInBlock() throws Exception {
    both();
  }

  @Test
  public void testMixedPropertiesInBlock() throws Exception {
    both();
  }

  @Test
  public void testWithMultipleSelection() throws Exception {
    both();
  }

  @Test
  public void testNoEscapeFromArray() throws Exception {
    both();
  }
}