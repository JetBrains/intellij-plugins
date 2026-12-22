// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.dmarcotte.handlebars.config;

import com.intellij.ide.util.PropertiesComponent;
import com.intellij.lang.Language;
import com.intellij.lang.html.HTMLLanguage;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.ModificationTracker;
import com.intellij.openapi.util.SimpleModificationTracker;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static com.dmarcotte.handlebars.config.Property.AUTOCOMPLETE_MUSTACHES;
import static com.dmarcotte.handlebars.config.Property.AUTO_COLLAPSE_BLOCKS;
import static com.dmarcotte.handlebars.config.Property.AUTO_GENERATE_CLOSE_TAG;
import static com.dmarcotte.handlebars.config.Property.COMMENTER_LANGUAGE_ID;
import static com.dmarcotte.handlebars.config.Property.DISABLED;
import static com.dmarcotte.handlebars.config.Property.ENABLED;
import static com.dmarcotte.handlebars.config.Property.FORMATTER;
import static com.dmarcotte.handlebars.config.Property.SHOULD_OPEN_HTML;

public final class HbConfig {

  private static final SimpleModificationTracker OPEN_HTML_AS_HANDLEBARS_TRACKER = new SimpleModificationTracker();

  public static boolean isAutoGenerateCloseTagEnabled() {
    return getBooleanPropertyValue(AUTO_GENERATE_CLOSE_TAG);
  }

  public static void setAutoGenerateCloseTagEnabled(boolean enabled) {
    setBooleanPropertyValue(AUTO_GENERATE_CLOSE_TAG, enabled);
  }

  public static boolean isAutocompleteMustachesEnabled() {
    return getBooleanPropertyValue(AUTOCOMPLETE_MUSTACHES);
  }

  public static void setAutocompleteMustachesEnabled(boolean enabled) {
    setBooleanPropertyValue(AUTOCOMPLETE_MUSTACHES, enabled);
  }

  public static boolean isFormattingEnabled() {
    return getBooleanPropertyValue(FORMATTER);
  }

  public static void setFormattingEnabled(boolean enabled) {
    setBooleanPropertyValue(FORMATTER, enabled);
  }

  public static boolean isAutoCollapseBlocksEnabled() {
    return getBooleanPropertyValue(AUTO_COLLAPSE_BLOCKS);
  }

  public static void setAutoCollapseBlocks(boolean enabled) {
    setBooleanPropertyValue(AUTO_COLLAPSE_BLOCKS, enabled);
  }

  public static @NotNull Language getCommenterLanguage() {
    final Language id = Language.findLanguageByID(getStringPropertyValue(COMMENTER_LANGUAGE_ID));
    return id == null ? HTMLLanguage.INSTANCE : id;
  }

  public static void setCommenterLanguage(Language language) {
    if (language == null) {
      setStringPropertyValue(COMMENTER_LANGUAGE_ID, null);
    }
    else {
      setStringPropertyValue(COMMENTER_LANGUAGE_ID, language.getID());
    }
  }

  public static String getRawOpenHtmlAsHandlebarsValue(Project project) {
    return getStringPropertyValue(SHOULD_OPEN_HTML, project);
  }

  public static boolean shouldOpenHtmlAsHandlebars(Project project) {
    String value = getRawOpenHtmlAsHandlebarsValue(project);
    return ENABLED.equals(value);
  }

  public static boolean setShouldOpenHtmlAsHandlebars(boolean value, Project project) {
    if (value != shouldOpenHtmlAsHandlebars(project)) {
      setBooleanPropertyValue(SHOULD_OPEN_HTML, value, project);
      OPEN_HTML_AS_HANDLEBARS_TRACKER.incModificationCount();
    }
    return true;
  }

  /**
   * Changes when the setting "Open HTML files as Handlebars" of a project changes.
   */
  public static @NotNull ModificationTracker getOpenHtmlAsHandlebarsTracker() {
    return OPEN_HTML_AS_HANDLEBARS_TRACKER;
  }

  private static String getStringPropertyValue(Property property, Project project) {
    return getProperties(project).getValue(property.getStringName(), property.getDefault());
  }

  private static @NotNull PropertiesComponent getProperties(@Nullable Project project) {
    return project == null ? PropertiesComponent.getInstance() : PropertiesComponent.getInstance(project);
  }

  private static void setStringPropertyValue(@NotNull Property property, @Nullable String value, @Nullable Project project) {
    getProperties(project).setValue(property.getStringName(), value, property.getDefault());
  }

  private static String getStringPropertyValue(Property property) {
    return getStringPropertyValue(property, null);
  }

  private static void setStringPropertyValue(Property property, String value) {
    setStringPropertyValue(property, value, null);
  }

  private static boolean getBooleanPropertyValue(Property property) {
    return ENABLED.equals(getStringPropertyValue(property));
  }

  private static void setBooleanPropertyValue(@NotNull Property property, boolean enabled, @Nullable Project project) {
    setStringPropertyValue(property, enabled ? ENABLED : DISABLED, project);
  }

  private static void setBooleanPropertyValue(Property property, boolean enabled) {
    setBooleanPropertyValue(property, enabled, null);
  }
}
