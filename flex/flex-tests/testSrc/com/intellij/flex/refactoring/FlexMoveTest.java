// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.execution.RunManager;
import com.intellij.flex.FlexTestOption;
import com.intellij.flex.FlexTestOptions;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.JSFixtureOptions;
import com.intellij.lang.javascript.JSMoveFixture;
import com.intellij.lang.javascript.flex.FlexModuleType;
import com.intellij.lang.javascript.flex.flexunit.FlexUnitRunnerParameters;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.intellij.lang.javascript.JSMoveFixture.jsMoveFixture;
import static com.intellij.lang.javascript.JSTestFixtures.jsProjectFixture;

/**
 * Moves ActionScript and MXML files. Flex updates the package statements, imports and references in
 * {@link com.intellij.javascript.flex.FlexMoveFileHandler}.
 */
@TestApplication
public class FlexMoveTest {
  private static final TestFixture<Project> projectFixture = jsProjectFixture();
  private final TestFixture<JSMoveFixture> js =
    jsMoveFixture(projectFixture, new JSFixtureOptions(FlexTestUtils.getTestDataPath("")).withBasePath("/move/")
      .withModuleType(FlexModuleType.MODULE_TYPE_ID));

  @BeforeEach
  void setUp() {
    CodeInsightTestFixture fixture = js.get().getFixture();
    FlexTestUtils.allowFlexVfsRootsFor(fixture.getTestRootDisposable(), "");
    FlexTestUtils.setupFlexSdk(fixture.getModule(), js.get().getTestName(false), getClass(), fixture.getTestRootDisposable());
  }

  private Module getModule() {
    return js.get().getFixture().getModule();
  }

  private RunManager getRunManager() {
    return RunManager.getInstance(js.get().getFixture().getProject());
  }

  @Test
  public void testMoveFile() {
    js.get().doTest("bar/MoveFile.as", "foo");
  }

  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testMoveFile2() {
    js.get().doTest("MoveFile2.mxml", "xxx");
  }

  @Test
  public void testMoveFileWithImport() {
    js.get().doTest("foo/MoveFileWithImport.as", "");
  }

  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testMoveMxmlFileWithImport() {
    js.get().doTest("foo/MoveMxmlFileWithImport.mxml", "");
  }

  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testMoveFileWithImportInMxml() {
    js.get().doTest("Two.as", "foo");
  }

  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testMxmlUsagesUpdated() {
    js.get().doTest("one/Foo.mxml", "two");
  }

  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testNoImport() {
    js.get().doTest("two/Baz.mxml", "one");
  }

  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testMxmlNamespacesUpdated() {
    js.get().doTest("pack/Bar.as", "pack/sub");
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testConfigUpdatedOnClassMove() {
    RunManager runManager = getRunManager();
    FlexTestUtils.createFlexUnitRunConfig(runManager, "SomeClass.testSomething()", getModule(), FlexUnitRunnerParameters.Scope.Method, "",
                                          "foo.bar.SomeClass", "testSomething", true);
    FlexTestUtils.createFlexUnitRunConfig(runManager, "SomeClass", getModule(), FlexUnitRunnerParameters.Scope.Class, "",
                                          "foo.bar.SomeClass", "", true);
    FlexTestUtils.createFlashRunConfig(runManager, getModule(), "SomeClass", "foo.bar.SomeClass", true);

    js.get().doTest("foo/bar/SomeClass.mxml", "");

    FlexTestUtils.checkFlexUnitRunConfig(runManager, getModule(), "SomeClass.testSomething()", "", "SomeClass", "testSomething");
    FlexTestUtils.checkFlexUnitRunConfig(runManager, getModule(), "SomeClass", "", "SomeClass", "");
    FlexTestUtils.checkFlashRunConfig(runManager, getModule(), "SomeClass", "SomeClass");
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testReferencesToAssetsUpdated() {
    js.get().doTest("one/asset.css", "two");
  }

  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @Test
  public void testMxmlWithReferencesToAssetsMoved() {
    js.get().doTest("one/Foo.mxml", "");
  }

  @FlexTestOptions(FlexTestOption.WithFlexSdk)
  @Test
  public void testMxmlImplementsList() {
    js.get().doTest("from/MyInterface.as", "to");
  }
}
