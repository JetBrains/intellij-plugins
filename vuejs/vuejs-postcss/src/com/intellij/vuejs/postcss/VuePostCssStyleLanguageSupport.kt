// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.vuejs.postcss

import com.intellij.lang.Language
import org.intellij.plugins.postcss.styleLanguageOrPostCss
import org.jetbrains.vuejs.lang.html.lexer.VueStyleLanguageSupport

internal class VuePostCssStyleLanguageSupport : VueStyleLanguageSupport {
  override fun styleLanguage(styleLang: String?): Language =
    styleLanguageOrPostCss(styleLang)
}
