// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.html.lexer

import com.intellij.lang.Language
import org.intellij.plugins.postcss.styleLanguageOrPostCss

/**
 * Returns the language of a `<style>` tag for the value [styleLang] of its `lang` attribute.
 * A tag without a known language gets PostCSS.
 */
fun styleLanguage(styleLang: String?): Language =
  styleLanguageOrPostCss(styleLang)
