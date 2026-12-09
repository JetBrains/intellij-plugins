// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.highlighting;

import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.flex.util.ActionScriptDaemonAnalyzerTestCase;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.JSTestOption;
import com.intellij.lang.javascript.JSTestOptions;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.command.CommandProcessor;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.TextEditor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Comparing;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.source.PsiFileImpl;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.ThrowableRunnable;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static com.intellij.flex.util.FlexHeavyFixtures.flexHeavyProjectFixture;
import static org.junit.jupiter.api.Assertions.assertNull;

@TestApplication
public class ActionScriptStubsTest extends ActionScriptDaemonAnalyzerTestCase {
  private static final TestFixture<Project> ourProjectFixture = flexHeavyProjectFixture();

  public ActionScriptStubsTest() {
    super(ourProjectFixture);
  }

  protected List<PsiFile> myPsiFiles = new ArrayList<>();

  @BeforeEach
  void setUp() throws Exception {
    FlexTestUtils.allowFlexVfsRootsFor(getTestRootDisposable(), FlexHighlightingTest.BASE_PATH);
  }

  @AfterEach
  void tearDown() throws Exception {
    myPsiFiles.clear();
  }

  @Override
  protected String getBasePath() {
    return "";
  }

  @NotNull
  @Override
  protected String getTestDataPath() {
    return FlexTestUtils.getTestDataPath(FlexHighlightingTest.BASE_PATH);
  }

  @Override
  protected String getExtension() {
    return "as";
  }

  @Override
  protected void setUpJdk() {
    FlexTestUtils.setupFlexSdk(myModule, getTestName(false), getClass(), getTestRootDisposable());
  }

  private void doTest(@Nullable final ThrowableRunnable<Exception> runnable, String... files) {
    Runnable r = runnable != null ? () -> {
      try {
        runnable.run();
      }
      catch (Exception e) {
        throw new RuntimeException(e);
      }
    } : null;
    doTestFor(true, r, files);
    assertNotParsed(myPsiFiles.subList(1, myPsiFiles.size())); // the first one was parsed during highlighting

    // we need to go though files open in editors
    EdtTestUtil.runInEdtAndWait(() -> {
      assertNotParsed(ContainerUtil.mapNotNull(FileEditorManager.getInstance(myProject).getOpenFiles(), virtualFile -> {
        if (Comparing.equal(virtualFile, myFile.getVirtualFile())) {
          return null; // this one is opened in editor
        }
        Document document = ((TextEditor)FileEditorManager.getInstance(myProject).getSelectedEditor(virtualFile)).getEditor().getDocument();
        return PsiDocumentManager.getInstance(myProject).getPsiFile(document);
      }));
    });
  }

  @Override
  protected VirtualFile configureByFiles(final File projectRoot, final VirtualFile @NotNull [] vFiles) throws IOException {
    VirtualFile result = super.configureByFiles(projectRoot, vFiles);
    ReadAction.runBlocking(() -> {
      for (VirtualFile vFile : vFiles) {
        // to have new instance of PsiFile created that will replace original that was parsed in order
        // to build stubs, this one should not be parsed and should get stub tree loaded from index
        PsiFile file = myPsiManager.findFile(vFile);
        myPsiFiles.add(file);
      }
    });

    assertNotParsed(myPsiFiles);
    return result;
  }

  @JSTestOptions(JSTestOption.WithLineMarkers)
  @Test
  public void testOverridingMarkersIncludes1() {
    doTest(null, getTestName(false) + ".as", getTestName(false) + "_2.as", getTestName(false) + "_3.as", getTestName(false) + "_4.as");
  }

  @JSTestOptions(JSTestOption.WithSymbolNames)
  @Test
  public void testCreateVariable() {
    doTest(() -> {
      final IntentionAction action =
        findActionWithText(getAvailableActions(myEditor, myFile), JavaScriptBundle
            .message("javascript.create.field.intention.name", "myfield"));
      CommandProcessor.getInstance().executeCommand(getProject(), () -> action.invoke(myProject, myEditor, myFile), "Create field", null);
      checkResultByFile(getBasePath() + "/" + getTestName(false) + "_after.as");
    }, getTestName(false) + ".as", "restparam.swc");
  }

  // yole: I don't know why we care whether a user-initiated operation such as "override methods" expands stubs or not
  public void _testNoParseOnMethodOverride() {
    doTest(() -> {
      PlatformTestUtil.invokeNamedAction("OverrideMethods");
      checkResultByFile(getBasePath() + "/" + getTestName(false) + "_after.as");
    }, getTestName(false) + ".as", getTestName(false) + "_2.as");
  }

  // kostya: I don't know why we care whether a user-initiated operation such as "delegate methods" expands stubs or not
  public void _testNoParseOnMethodDelegate() {
    doTest(() -> {
      PlatformTestUtil.invokeNamedAction("DelegateMethods");
      checkResultByFile(getBasePath() + "/" + getTestName(false) + "_after.as");
    }, getTestName(false) + ".as", getTestName(false) + "_2.as");
  }

  private static void assertNotParsed(Collection<PsiFile> psiFiles) {
    for (PsiFile file : psiFiles) {
      if (file instanceof PsiFileImpl) {
        assertNull(((PsiFileImpl)file).getTreeElement(), "File should not be parsed before stubs test");
      }
    }
  }
}
