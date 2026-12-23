// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript

import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.javascript.JavaScriptBundle
import com.intellij.lang.javascript.psi.JSDefinitionExpression
import com.intellij.lang.javascript.psi.JSFunctionExpression
import com.intellij.lang.javascript.psi.JSNamedElement
import com.intellij.lang.javascript.validation.JSAnnotatorProblemReporter
import com.intellij.psi.PsiElement

/**
 * Reports the reserved words of ActionScript as names. It uses the profile entry of the JavaScript inspection,
 * and [ActionScriptReplacedProblemSuppressor] removes the problems of that inspection, because JavaScript has other reserved words.
 */
internal class ActionScriptReservedWordAnnotator : Annotator {
  override fun annotate(element: PsiElement, holder: AnnotationHolder) {
    if (element !is JSNamedElement || element is JSDefinitionExpression) return
    if (element is JSFunctionExpression && element.ownNameIdentifier == null) return
    val nameIdentifier = element.nameIdentifier ?: return
    if (nameIdentifier.text !in RESERVED_WORDS) return
    JSAnnotatorProblemReporter(holder).registerProblem(element, nameIdentifier.textRange,
                                                       JavaScriptBundle.message("reserved.word.used.as.name.error.string"), null,
                                                       TOOL_ID, LocalQuickFix.EMPTY_ARRAY, IntentionAction.EMPTY_ARRAY)
  }

  companion object {
    const val TOOL_ID: String = "ReservedWordUsedAsNameJS"

    // https://help.adobe.com/en_US/ActionScript/3.0_ProgrammingAS3_Flex/WS5b3ccc516d4fbf351e63e3d118a9b90204-7f9b.html
    private val RESERVED_WORDS = setOf(
      // reserved words
      "as", "break", "case", "catch", "class", "const", "continue", "default", "delete", "do", "else", "extends", "false", "finally",
      "for", "function", "if", "implements", "import", "in", "instanceof", "interface", "internal", "is", "native", "new", "null",
      "package", "private", "protected", "public", "return", "super", "switch", "this", "throw", "to", "true", "try", "typeof", "use",
      "var", "void", "while", "with",
      // syntactic keywords
      "each", "get", "set", "namespace", "include", "dynamic", "final", "override", "static",
      // future reserved words
      "abstract", "boolean", "byte", "cast", "char", "debugger", "double", "enum", "export", "float", "goto", "intrinsic", "long",
      "prototype", "short", "synchronized", "throws", "transient", "type", "virtual", "volatile",
    )
  }
}
