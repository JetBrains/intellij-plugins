/*
 * Copyright 2000-2013 JetBrains s.r.o.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.intellij.coldFusion;

import com.intellij.openapi.project.Project;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.TestDataPath;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NonNls;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;

@TestApplication
@TestDataPath("$PROJECT_ROOT/contrib/CFML/testData/manipulator")
public class CfmlFileReferenceTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), true);
  }

  @Test
  public void testRename() {
    doRenameFileTest("newName.test.cfml", "<cfinclude template=\"rename.test.cfml\">");
  }

  @Test
  public void testRenameInScript() {
    doRenameFileTest("newName.test.cfml", """
      <cfscript>
          include "renameInScript.test.cfml";

      </cfscript>""");
  }

  @Test
  public void testMoveOldFile() throws Throwable {
    doMoveFileTest("testDir", "<cfinclude template=\"moveOldFile.test.cfml\">");
  }

  @Test
  public void testMoveOldFileInScript() throws Throwable {
    doMoveFileTest("testDir", """
      <cfscript>
          include "testDir/moveOldFileInScript.test.cfml";

      </cfscript>""");
  }

  @Test
  public void testFileReferencesWithErrors() {
    doHighlighting();
  }

  @Test
  public void testFileReferencesWithErrorsInScript() {
    doHighlighting();
  }

  private void doRenameFileTest(final String newName, String fileTextWithReference) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(Util.getInputDataFileName(myTestName));
    myFixture.addFileToProject("fileWithReference.test.cfml", fileTextWithReference);
    EdtTestUtil.runInEdtAndWait(() -> myFixture.renameElement(myFixture.getFile(), newName));
    myFixture.checkResultByFile("fileWithReference.test.cfml", Util.getExpectedDataFileName(myTestName), false);
  }

  @Test
  public void testFileNameAttributeCompletion() {
    doTestCompletionVariants("rename.test.cfml", "moveOldFile.test.cfml", "fileNameAttributeCompletion.test.cfml");
  }

  @Test
  public void testFilePathInScriptCompletion() {
    doTestCompletionVariants("rename.test.cfml", "moveOldFile.test.cfml", "filePathInScriptCompletion.test.cfml");
  }


  private void doMoveFileTest(final String newPath, String fileTextWithReference) throws Exception {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(Util.getInputDataFileName(myTestName));
    myFixture.getTempDirFixture().findOrCreateDir(newPath);
    myFixture.addFileToProject("fileWithMoveReference.test.cfml", fileTextWithReference);
    EdtTestUtil.runInEdtAndWait(() -> myFixture.moveFile(Util.getInputDataFileName(myTestName), newPath));
    myFixture.checkResultByFile("fileWithMoveReference.test.cfml", Util.getExpectedDataFileName(myTestName), false);
  }

  private void doTestCompletionVariants(@NonNls String... items) {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    String inputDataFileName = Util.getInputDataFileName(myTestName);
    myFixture.addFileToProject("rename.test.cfml", "");
    myFixture.addFileToProject("moveOldFile.test.cfml", "");
    myFixture.testCompletionVariants(inputDataFileName, items);
  }

  private void doHighlighting() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFile(Util.getInputDataFileName(myTestName));
    myFixture.addFileToProject("rename.test.cfml", "");
    myFixture.addFileToProject("moveOldFile.test.cfml", "");
    myFixture.testHighlighting(true, false, true);
  }
}





