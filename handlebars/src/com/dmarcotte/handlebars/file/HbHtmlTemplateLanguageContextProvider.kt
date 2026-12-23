// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.dmarcotte.handlebars.file

import com.dmarcotte.handlebars.config.HbConfig
import com.dmarcotte.handlebars.file.HbLanguageSubstitutor.HTML_TEMPLATE_LANGUAGE_HANDLEBARS
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.PolyContextName
import com.intellij.polySymbols.context.PolyContextProvider
import com.intellij.polySymbols.html.KIND_HTML_TEMPLATE_LANGUAGE
import com.intellij.psi.util.CachedValueProvider

/**
 * Gives the PolyContext kind [KIND_HTML_TEMPLATE_LANGUAGE] the value [HTML_TEMPLATE_LANGUAGE_HANDLEBARS].
 *
 * - A Handlebars file, also a Meteor Spacebars file, gets the value, so its HTML stays plain HTML, also in a project with a web framework, such as Vue.
 * - Each folder gets the value when the setting "Open HTML files as Handlebars" is on.
 *   Then [HbLanguageSubstitutor] opens the HTML files of the folder as Handlebars.
 *   A `.jb-context` file can give the value to the HTML files of one folder, or give them another value.
 *
 * The backend sends the value to the split-mode frontend, so each side that parses a file gets the same language.
 */
internal class HbHtmlTemplateLanguageContextProvider : PolyContextProvider {

  override fun getPossibleContextNames(): Set<PolyContextName> = setOf(HTML_TEMPLATE_LANGUAGE_HANDLEBARS)

  override fun getContextName(project: Project, file: VirtualFile): PolyContextName? =
    HTML_TEMPLATE_LANGUAGE_HANDLEBARS.takeIf { file.fileType is HbFileType }

  override fun getContextNames(project: Project, directory: VirtualFile): CachedValueProvider.Result<Map<PolyContextName, Int>> {
    // The setting applies to the whole project, so the match is as weak as a match of a module-level library.
    val names = if (HbConfig.shouldOpenHtmlAsHandlebars(project)) mapOf(HTML_TEMPLATE_LANGUAGE_HANDLEBARS to Int.MAX_VALUE) else emptyMap()
    return CachedValueProvider.Result(names, HbConfig.getOpenHtmlAsHandlebarsTracker())
  }
}
