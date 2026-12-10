// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.plugins.cucumber.psi;

import org.jetbrains.plugins.cucumber.psi.i18n.JsonGherkinKeywordProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class Gherkin6KeywordProviderTest {
  GherkinKeywordProvider myKeywordProvider;

  @Test
  public void testRule() {
    final Collection<String> keywords = myKeywordProvider.getKeywordsTable("en").getRuleKeywords();
    assertTrue(keywords.contains("Rule"));
  }

  @Test
  public void testExample() {
    final Collection<String> keywords = myKeywordProvider.getKeywordsTable("en").getScenarioKeywords();
    assertTrue(keywords.contains("Example"));
  }

  @BeforeEach
  void setUp() {
    myKeywordProvider = JsonGherkinKeywordProvider.getKeywordProvider(true);
  }

  @AfterEach
  void tearDown() {
    myKeywordProvider = null;
  }
}
