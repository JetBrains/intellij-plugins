package org.jetbrains.plugins.cucumber.psi;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GherkinKeywordTableTest {
  private final GherkinKeywordTable keywordTable = new GherkinKeywordTable();

  @Test
  public void initiallyTheTableDoesNotContainAKeyword() {
    assertFalse(keywordTable.tableContainsKeyword(GherkinTokenTypes.FEATURE_KEYWORD, "keyword"));
  }

  @Test
  public void giveInformationAboutContainedKeys() {
    keywordTable.put(GherkinTokenTypes.FEATURE_KEYWORD, "keyword");
    assertTrue(keywordTable.tableContainsKeyword(GherkinTokenTypes.FEATURE_KEYWORD, "keyword"));
  }
}
