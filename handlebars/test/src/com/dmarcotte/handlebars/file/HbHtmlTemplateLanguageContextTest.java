// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.dmarcotte.handlebars.file;

import com.dmarcotte.handlebars.HbLanguage;
import com.dmarcotte.handlebars.util.HbTestUtils;
import com.intellij.ide.impl.OpenProjectTask;
import com.intellij.lang.Language;
import com.intellij.lang.html.HTMLLanguage;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.polySymbols.context.PolyContext;
import com.intellij.polySymbols.html.HtmlContextKinds;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.RunInEdt;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.TestDisposable;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static com.dmarcotte.handlebars.file.HbLanguageSubstitutor.HTML_TEMPLATE_LANGUAGE_HANDLEBARS;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.codeInsightFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.moduleFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.projectFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.tempPathFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The PolyContext kind {@code html-template-language} selects Handlebars for an HTML file.
 * A Handlebars file gets the value {@code handlebars}, so the web framework substitutor keeps its HTML plain.
 */
@TestApplication
@RunInEdt(allMethods = true, writeIntent = true)
public class HbHtmlTemplateLanguageContextTest {
  private final TestFixture<Path> pathFixture = tempPathFixture();
  @SuppressWarnings("deprecation")
  private final TestFixture<Project> projectFixture = projectFixture(pathFixture, OpenProjectTask.build(), true);
  @SuppressWarnings("unused")
  private final TestFixture<Module> moduleFixture = moduleFixture(projectFixture, pathFixture, true);
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = codeInsightFixture(projectFixture, pathFixture);

  @TestDisposable
  private Disposable testRootDisposable;

  @Test
  public void testHandlebarsFileGetsHandlebars() {
    VirtualFile file = fixture().addFileToProject("page.hbs", "<div>{{x}}</div>").getVirtualFile();
    assertEquals(HTML_TEMPLATE_LANGUAGE_HANDLEBARS,
                 PolyContext.get(HtmlContextKinds.KIND_HTML_TEMPLATE_LANGUAGE, file, fixture().getProject()));
  }

  @Test
  public void testHtmlFileStaysHtmlWithoutSetting() {
    assertEquals(HTMLLanguage.INSTANCE, languageOf("plain.html"));
  }

  @Test
  public void testSettingOpensHtmlFileAsHandlebars() {
    HbTestUtils.setOpenHtmlAsHandlebars(true, fixture().getProject(), testRootDisposable);
    assertEquals(HbLanguage.INSTANCE, languageOf("page.html"));
  }

  @Test
  public void testContextFileOpensHtmlFilesOfItsFolderAsHandlebars() {
    fixture().addFileToProject("templates/" + PolyContext.POLY_CONTEXT_FILE,
                               "{ \"" + HtmlContextKinds.KIND_HTML_TEMPLATE_LANGUAGE + "\": \"" + HTML_TEMPLATE_LANGUAGE_HANDLEBARS + "\" }");
    assertEquals(HbLanguage.INSTANCE, languageOf("templates/page.html"));
    assertEquals(HTMLLanguage.INSTANCE, languageOf("static/page.html"));
  }

  private CodeInsightTestFixture fixture() {
    return codeInsightFixture.get();
  }

  private Language languageOf(String path) {
    return fixture().addFileToProject(path, "<div>{{x}}</div>").getViewProvider().getBaseLanguage();
  }
}
