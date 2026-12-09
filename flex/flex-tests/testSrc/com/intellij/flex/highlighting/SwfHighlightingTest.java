// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package com.intellij.flex.highlighting;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.JSDaemonAnalyzerFixture;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.JarFileSystem;
import com.intellij.openapi.vfs.StandardFileSystems;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertFalse;

@TestApplication
public class SwfHighlightingTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testMethodName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
    codeInsightFixture.get().setTestDataPath(getTestDataPath());
  }

  @NotNull
  private String getTestDataPath() {
    return FlexTestUtils.getTestDataPath(FlexHighlightingTest.BASE_PATH);
  }

  @Test
  public void testLineMarkersInSwf() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    final String testName = PlatformTestUtil.getTestName(testMethodName, false);
    FlexTestUtils.addLibrary(myFixture.getModule(), "flex lib", getTestDataPath(), testName + ".swc", null, null);
    try {
      VirtualFile swcFile = StandardFileSystems.local().findFileByPath(getTestDataPath() + "/" + testName + ".swc");
      VirtualFile swfFile = JarFileSystem.getInstance().getJarRootForLocalFile(swcFile).findChild("library.swf");
      EdtTestUtil.runInEdtAndWait(() -> {
        myFixture.openFileInEditor(swfFile);
        JSDaemonAnalyzerFixture.checkHighlightByFile(myFixture, getTestDataPath() + "/" + PlatformTestUtil.getTestName(testMethodName, false) + ".as");
      });
    }
    finally {
      FlexTestUtils.removeLibrary(myFixture.getModule(), "flex lib");
    }
  }

  @Test
  public void testProtectSwf() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    VirtualFile vFile = StandardFileSystems.local().findFileByPath(getTestDataPath() + "/" + PlatformTestUtil.getTestName(testMethodName, false) + ".swf");
    EdtTestUtil.runInEdtAndWait(() -> {
      myFixture.openFileInEditor(vFile);
      assertFalse(FileDocumentManager.getInstance().requestWriting(myFixture.getEditor().getDocument(), myFixture.getProject()));
    });
  }
}
