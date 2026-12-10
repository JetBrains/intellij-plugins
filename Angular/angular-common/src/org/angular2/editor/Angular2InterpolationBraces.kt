// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.editor

import com.intellij.lang.javascript.JSInjectionBracesUtil
import com.intellij.openapi.util.Pair
import com.intellij.psi.PsiElement
import com.intellij.util.NullableFunction
import org.angular2.lang.html.Angular2HtmlLanguage
import org.jetbrains.annotations.ApiStatus

@ApiStatus.Internal
object Angular2InterpolationBraces {
  val BRACES_FACTORY: NullableFunction<PsiElement, Pair<String, String>> = JSInjectionBracesUtil
    .delimitersFactory(Angular2HtmlLanguage.displayName) { _, _ -> null }/* no support for custom delimiters*/
}
