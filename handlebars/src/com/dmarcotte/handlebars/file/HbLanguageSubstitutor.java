// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.dmarcotte.handlebars.file;

import com.dmarcotte.handlebars.HbLanguage;
import com.intellij.ide.highlighter.HtmlFileType;
import com.intellij.lang.Language;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.fileTypes.FileTypeRegistry;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.polySymbols.context.PolyContext;
import com.intellij.polySymbols.html.HtmlContextKinds;
import com.intellij.psi.LanguageSubstitutor;
import com.intellij.testFramework.LightVirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Opens an HTML file as Handlebars when the PolyContext kind {@code html-template-language} of the file is
 * {@link #HTML_TEMPLATE_LANGUAGE_HANDLEBARS}, see {@link HbHtmlTemplateLanguageContextProvider}.
 */
public class HbLanguageSubstitutor extends LanguageSubstitutor {
  /**
   * The value of the PolyContext kind {@code html-template-language} that selects Handlebars.
   */
  public static final String HTML_TEMPLATE_LANGUAGE_HANDLEBARS = "handlebars";

  @Override
  public @Nullable Language getLanguage(@NotNull VirtualFile file, @NotNull Project project) {
    if (file instanceof LightVirtualFile || !FileTypeRegistry.getInstance().isFileOfType(file, HtmlFileType.INSTANCE)) {
      return null;
    }
    String htmlTemplateLanguage = ReadAction.compute(() -> PolyContext.get(HtmlContextKinds.KIND_HTML_TEMPLATE_LANGUAGE, file, project));
    return HTML_TEMPLATE_LANGUAGE_HANDLEBARS.equals(htmlTemplateLanguage) ? HbLanguage.INSTANCE : null;
  }
}
