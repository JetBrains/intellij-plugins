// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.codeInsight

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.lang.javascript.psi.JSExpression
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.xml.XmlAttributeValue
import com.intellij.util.asSafely
import org.jetbrains.vuejs.lang.expr.psi.VueJSEmbeddedExpressionContent
import org.jetbrains.vuejs.lang.html.VueLanguage

/**
 * Convert to camel-case.
 */
fun toAsset(name: String, capitalized: Boolean = false): String {
  val result = StringBuilder()
  var nextCapitalized = capitalized
  for (ch in name) {
    when {
      ch == '-' -> nextCapitalized = true
      nextCapitalized -> {
        result.append(StringUtil.toUpperCase(ch))
        nextCapitalized = false
      }
      else -> result.append(ch)
    }
  }
  return result.toString()
}

inline fun <reified T : JSExpression> XmlAttributeValue.findJSExpression(): T? =
  findVueJSEmbeddedExpressionContent()?.firstChild as? T

fun XmlAttributeValue.findVueJSEmbeddedExpressionContent(): VueJSEmbeddedExpressionContent? {
  val root = when {
    language === VueLanguage ->
      children.find { it is ASTWrapperPsiElement }
    textLength >= 2 ->
      InjectedLanguageManager.getInstance(project)
        .findInjectedElementAt(containingFile, textOffset + 1)
        ?.containingFile
    else -> null
  }
  return root?.firstChild?.asSafely<VueJSEmbeddedExpressionContent>()
}
