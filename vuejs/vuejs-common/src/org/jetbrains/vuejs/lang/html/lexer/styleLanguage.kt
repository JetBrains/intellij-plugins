// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.html.lexer

import com.intellij.lang.Language
import com.intellij.lang.css.CSSLanguage
import com.intellij.openapi.components.service
import org.jetbrains.annotations.ApiStatus

/** Returns the language of a `<style>` tag for the value [styleLang] of its `lang` attribute. */
fun styleLanguage(styleLang: String?): Language =
  service<VueStyleLanguageSupport>().styleLanguage(styleLang)

/**
 * Gives the language of a `<style>` tag.
 *
 * The default knows CSS and its dialects, and it gives CSS for a tag without a known language.
 * The full Vue plugin overrides the service, so that such a tag gets PostCSS.
 */
@ApiStatus.Internal
interface VueStyleLanguageSupport {
  fun styleLanguage(styleLang: String?): Language
}

internal class VueDefaultStyleLanguageSupport : VueStyleLanguageSupport {
  override fun styleLanguage(styleLang: String?): Language {
    val cssLanguage = CSSLanguage.INSTANCE
    if (styleLang == null || styleLang.equals("text/css", ignoreCase = true))
      return cssLanguage

    return cssLanguage.dialects.firstOrNull { dialect ->
      dialect.id.equals(styleLang, ignoreCase = true)
      || dialect.mimeTypes.any { it.equals(styleLang, ignoreCase = true) }
    } ?: cssLanguage
  }
}
