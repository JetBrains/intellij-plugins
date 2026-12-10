// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.inspections;

import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.codeInspection.NonAsciiCharactersInspection;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.fixtures.CodeInsightTestUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.plugins.cucumber.psi.GherkinFileType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class CucumberTableInspectionTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();

  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);

  @BeforeEach
  void setUp() {
    codeInsightFixture.get().enableInspections(CucumberTableInspection.class);
  }

  @Test
  public void testColumnUnused() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText(GherkinFileType.INSTANCE, """
      Feature: Sample feature
      
        Scenario Outline: Decodes timestamp (<Timestamp>) + Description
          Given a timestamp of <Timestamp> and description
          When the uplink decoder is called
          Then it should be decoded
      
          Examples:
            | Timestamp  | <warning descr="Unused table column">Description</warning>          |
            | 0          | <warning descr="Unused table column">Minimum</warning>              |
            | 0xFF       | <warning descr="Unused table column">Maximum 8 bit value</warning>  |
            | 0xFFFF     | <warning descr="Unused table column">Maximum 16 bit value</warning> |
            | 0xFFFFFF   | <warning descr="Unused table column">Maximum 24 bit value</warning> |
            | 0xFFFFFFFF | <warning descr="Unused table column">Maximum 32 bit value</warning> |
      """);

    myFixture.checkHighlighting();
  }

  @Test
  public void testColumnUsed() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText(GherkinFileType.INSTANCE, """
      Feature: Sample feature
      
        Scenario Outline: Decodes with <Description> timestamp (<Timestamp>)
          Given a timestamp of <Timestamp> and description of <Description>
          When the uplink decoder is called
          Then it should be decoded
      
          Examples:
            | Timestamp  | Description          |
            | 0          | Minimum              |
            | 0xFF       | Maximum 8 bit value  |
            | 0xFFFF     | Maximum 16 bit value |
            | 0xFFFFFF   | Maximum 24 bit value |
            | 0xFFFFFFFF | Maximum 32 bit value |
      """);

    myFixture.checkHighlighting();
  }

  // Test for IDEA-261249
  @Test
  public void testColumnOnlyUsedInScenarioOutline() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText(GherkinFileType.INSTANCE, """
      Feature: Sample feature
      
        Scenario Outline: Decodes with <Description> timestamp (<Timestamp>)
          Given a timestamp of <Timestamp>
          When the uplink decoder is called
          Then it should be decoded
      
          Examples:
            | Timestamp  | Description          |
            | 0          | Minimum              |
            | 0xFF       | Maximum 8 bit value  |
            | 0xFFFF     | Maximum 16 bit value |
            | 0xFFFFFF   | Maximum 24 bit value |
            | 0xFFFFFFFF | Maximum 32 bit value |
      """);

    myFixture.checkHighlighting();
  }

  // Test for IDEA-245889
  @Test
  public void testParameterWrappedInDoubleCaret() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText(GherkinFileType.INSTANCE, """
      Feature: Sample feature
      
        Scenario Outline: Double caret test
          Given my another step definition with param "<<param>>"
          Examples:
            | param |
            | hello |
            | there |
      """);

    myFixture.checkHighlighting();
  }

  @Test
  public void testOnlyHeaderRowCellsHaveNameIdentifiers() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    // Only header row cells in Examples hold identifiers, other cells and all cells in data tables do not hold identifiers.
    // Enable NonAsciiCharacterInspection to detect which cells are treated as identifiers.
    myFixture.enableInspections(NonAsciiCharactersInspection.class);
    myFixture.configureByText(GherkinFileType.INSTANCE, """
      Feature: My feature
        Scenario Outline: My scenario
        Given following data table
            | name   | ü|
            | Aslak  | ü  |
        When I ask user <ü> for input
        Then something happens
          Examples:
            | <warning descr="Non-ASCII characters">ü</warning> |
            | Alice |
            | Bob |
            | ü |
      """);

    myFixture.checkHighlighting();
  }

  @Test
  public void testRemoveUnusedColumn() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByText(GherkinFileType.INSTANCE, """
      Feature: Foo
        Scenario Outline: Bar
          Given something <used>
        Examples:
          | unused | used |
          | indeed | yeah |
      """);

    final List<IntentionAction> fixes = myFixture.getAllQuickFixes();
    final IntentionAction quickFix = CodeInsightTestUtil.findIntentionByText(fixes, "Remove unused column");
    assertNotNull(quickFix);
    myFixture.launchAction(quickFix);

    myFixture.checkResult("""
      Feature: Foo
        Scenario Outline: Bar
          Given something <used>
        Examples:
          | used |
          | yeah |
      """);
  }
}
