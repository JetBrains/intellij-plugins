// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.flex.FlexModuleType;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.refactoring.introduceField.JSIntroduceFieldSettings;
import com.intellij.openapi.project.Project;
import com.intellij.refactoring.util.CommonRefactoringUtil;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.intellij.lang.javascript.refactoring.introduceField.JSIntroduceFieldSettings.InitializationPlace.Constructor;
import static com.intellij.lang.javascript.refactoring.introduceField.JSIntroduceFieldSettings.InitializationPlace.CurrentMethod;
import static com.intellij.lang.javascript.refactoring.introduceField.JSIntroduceFieldSettings.InitializationPlace.FieldDeclaration;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertThrows;

@TestApplication
public class FlexIntroduceFieldTest {
  private static final String BASE_PATH = "refactoring/introduceField/";

  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture(FlexModuleType.MODULE_TYPE_ID);
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);
  private String testName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    CodeInsightTestFixture fixture = codeInsightFixture.get();
    fixture.setTestDataPath(FlexTestUtils.getTestDataPath(BASE_PATH));
    testName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), false);
    FlexTestUtils.allowFlexVfsRootsFor(fixture.getTestRootDisposable(), BASE_PATH);
    FlexTestUtils.setupFlexSdk(fixture.getModule(), testName, getClass(), fixture.getTestRootDisposable());
  }

  private void doTest(String ext) {
    doTest(false, JSAttributeList.AccessType.PRIVATE, FieldDeclaration, ext);
  }

  private void doTest(boolean replaceAll,
                      JSAttributeList.AccessType accessType,
                      JSIntroduceFieldSettings.InitializationPlace initializationPlace,
                      String ext) {
    CodeInsightTestFixture fixture = codeInsightFixture.get();
    EdtTestUtil.runInEdtAndWait(() -> fixture.configureByFile(testName + "." + ext));
    introduce(new TestActionScriptIntroduceFieldHandler("created", replaceAll, accessType, initializationPlace));
    EdtTestUtil.runInEdtAndWait(() -> fixture.checkResultByFile(testName + "_after." + ext));
  }

  private void introduce(TestActionScriptIntroduceFieldHandler handler) {
    CodeInsightTestFixture fixture = codeInsightFixture.get();
    EdtTestUtil.runInEdtAndWait(() -> {
      handler.invoke(fixture.getProject(), fixture.getEditor(), fixture.getFile(), null);
      ActionScriptIntroduceVariableTestUtil.waitForHandler();
    });
  }

  private void introduceFieldInCurrentMethod() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, CurrentMethod, "js2");
  }

  @Test
  public void testBasic() {
    doTest("js2");
  }

  @Test
  public void testWorkingInMxml() {
    doTest("mxml");
  }

  @Test
  public void testNoIntroduce() {
    CodeInsightTestFixture fixture = codeInsightFixture.get();
    EdtTestUtil.runInEdtAndWait(() -> fixture.configureByFile(testName + ".js2"));
    assertThrows(CommonRefactoringUtil.RefactoringErrorHintException.class,
                 () -> introduce(new TestActionScriptIntroduceFieldHandler("foo", false, JSAttributeList.AccessType.PACKAGE_LOCAL,
                                                                          CurrentMethod)));
  }

  @Test
  public void testModifier() {
    doTest(true, JSAttributeList.AccessType.PROTECTED, FieldDeclaration, "js2");
  }

  @Test
  public void testInitializeInConstructor() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, Constructor, "js2");
  }

  @Test
  public void testInitializeInConstructor2() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, Constructor, "js2");
  }

  @Test
  public void testInitializeInConstructor3() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, Constructor, "js2");
  }

  @Test
  public void testInitializeInCurrentMethod() {
    introduceFieldInCurrentMethod();
  }

  @Test
  public void testInitializeInCurrentMethod2() {
    introduceFieldInCurrentMethod();
  }

  @Test
  public void testInitializeInCurrentMethod3() {
    introduceFieldInCurrentMethod();
  }

  @Test
  public void testStatic() {
    introduceFieldInCurrentMethod();
  }

  @Test
  public void testIntroduceToWorkOverVar() {
    introduceFieldInCurrentMethod();
  }

  @Disabled("The JavaScript type evaluation gives int|* for a variable that is not the first in an ActionScript var statement")
  @Test
  public void testIntroduceToWorkOverVar_4() {
    introduceFieldInCurrentMethod();
  }

  @Test
  public void testIntroduceToWorkOverVar_2() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, Constructor, "js2");
  }

  @Test
  public void testIntroduceToWorkOverVar_2_2() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, Constructor, "js2");
  }

  @Test
  public void testIntroduceToWorkOverVar_3() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, FieldDeclaration, "js2");
  }

  @Test
  public void testIntroduceToWorkOverVar_3_2() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, FieldDeclaration, "js2");
  }

  @Test
  public void testIntroduceToWorkOverVar_5() {
    introduceFieldInCurrentMethod();
  }

  @Test
  public void testIntroduceToWorkOverVar_6() {
    doTest(true, JSAttributeList.AccessType.PRIVATE, FieldDeclaration, "js2");
  }
}
