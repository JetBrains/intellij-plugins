package org.jetbrains.plugins.cucumber.psi;

import org.jetbrains.plugins.cucumber.psi.i18n.JsonGherkinKeywordProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class JsonGherkinKeywordProviderTest {
  private GherkinKeywordProvider myKeywordProvider;

  @BeforeEach
  void setUp() {
    myKeywordProvider = buildKeywordProvider();
  }

  private static GherkinKeywordProvider buildKeywordProvider() {
    ClassLoader classLoader = JsonGherkinKeywordProvider.class.getClassLoader();
    InputStream inputStream = classLoader.getResourceAsStream("gherkin-languages.json");
    return new JsonGherkinKeywordProvider(inputStream);
  }

  @Test
  public void testKeywords() {
    final Collection<String> keywords = myKeywordProvider.getAllKeywords("en");
    assertTrue(keywords.contains("Feature"));
  }

  @Test
  public void testKeywordsTable_Feature() {
    assertTrue(getKeywordsTableEn().getFeaturesSectionKeywords().contains("Feature"));
  }

  @Test
  public void testKeywordsTable_ScenarioLike() {
    final Collection<String> keywords = getKeywordsTableEn().getScenarioLikeKeywords();
    assertTrue(keywords.contains("Scenario"));
    assertTrue(keywords.contains("Scenario Outline"));
  }

  @Test
  public void testKeywordsTable_Examples() {
    assertTrue(getKeywordsTableEn().getExampleSectionKeywords().contains("Examples"));
  }

  @Test
  public void testKeywordsTable_ExamplesRu() {
    // Beware that translation "Значения" is not official and was added as an exception (RUBY-29359). It needs to stay.
    assertTrue(getKeywordsTableRu().getExampleSectionKeywords().containsAll(List.of("Примеры", "Значения")));
  }

  @Test
  public void testKeywordsTable_BackGround() {
    assertTrue(getKeywordsTableEn().getBackgroundKeywords().contains("Background"));
  }

  @Test
  public void testKeywordsTable_Feature_Fi() {
    assertTrue(getKeywordsTableFi().getFeaturesSectionKeywords().contains("Ominaisuus"));
  }

  @Test
  public void testKeywordsTable_ScenarioLike_Fi() {
    final Collection<String> keywords = getKeywordsTableFi().getScenarioLikeKeywords();
    assertTrue(keywords.contains("Tapaus"));
    assertTrue(keywords.contains("Tapausaihio"));
  }

  @Test
  public void testKeywordsTable_Examples_Fi() {
    assertTrue(getKeywordsTableFi().getExampleSectionKeywords().contains("Tapaukset"));
  }

  @Test
  public void testKeywordsTable_BackGround_Fi() {
    assertTrue(getKeywordsTableFi().getBackgroundKeywords().contains("Tausta"));
  }

  @Test
  public void testCompositeKeywords() {
    final Collection<String> keywords = myKeywordProvider.getAllKeywords("en");
    assertTrue(keywords.contains("Scenarios"));
  }

  @Test
  public void testLanguage() {
    assertTrue(myKeywordProvider.getAllKeywords("fi").contains("Tapausaihio"));
    assertEquals(GherkinTokenTypes.FEATURE_KEYWORD, myKeywordProvider.getTokenType("fi", "Ominaisuus"));
  }

  @Test
  public void testSpaceAfterKeyword() {
    assertTrue(myKeywordProvider.isSpaceRequiredAfterKeyword("en", "Given"));
    assertFalse(myKeywordProvider.isSpaceRequiredAfterKeyword("fr", "Lorsqu'"));
    assertTrue(myKeywordProvider.isSpaceRequiredAfterKeyword("pl", "Zakładając"));
    assertFalse(myKeywordProvider.isSpaceRequiredAfterKeyword("pl", "Zakładając,"));
  }

  @Test
  public void testNonKeywords() {
    final Collection<String> keywords = myKeywordProvider.getAllKeywords("en");
    assertFalse(keywords.contains("English"));
    assertFalse(keywords.contains("UTF-8"));
  }

  @Test
  public void testTokenType() {
    assertEquals(GherkinTokenTypes.STEP_KEYWORD, myKeywordProvider.getTokenType("en", "And"));
    assertEquals(GherkinTokenTypes.STEP_KEYWORD, myKeywordProvider.getTokenType("en", "*"));
  }

  @Test
  public void testStepKeyword() {
    assertTrue(myKeywordProvider.isStepKeyword("Given"));
    assertTrue(myKeywordProvider.isStepKeyword("Oletetaan"));
    assertFalse(myKeywordProvider.isStepKeyword("Feature"));
  }

  private GherkinKeywordTable getKeywordsTableEn() {
    return myKeywordProvider.getKeywordsTable("en");
  }

  private GherkinKeywordTable getKeywordsTableFi() {
    return myKeywordProvider.getKeywordsTable("fi");
  }

  private GherkinKeywordTable getKeywordsTableRu() {
    return myKeywordProvider.getKeywordsTable("ru");
  }
}
