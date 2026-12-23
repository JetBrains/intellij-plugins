// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.editing

import com.intellij.codeInsight.editorActions.ExtendWordSelectionHandlerBase
import com.intellij.lang.actionscript.ActionScriptElementTypes
import com.intellij.lang.javascript.JSTokenTypes
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.util.elementType
import com.intellij.util.text.CharArrayUtil

/**
 * Selects all members of a class, without the braces.
 */
internal class ActionScriptClassBodySelectioner : ExtendWordSelectionHandlerBase() {
  override fun canSelect(e: PsiElement): Boolean = e.elementType === ActionScriptElementTypes.ACTIONSCRIPT_CLASS

  override fun select(e: PsiElement, editorText: CharSequence, cursorOffset: Int, editor: Editor): List<TextRange> {
    val leftBrace = e.node.findChildByType(JSTokenTypes.LBRACE) ?: return emptyList()
    val rightBrace = e.node.findChildByType(JSTokenTypes.RBRACE) ?: return emptyList()
    val start = CharArrayUtil.shiftForward(editorText, CharArrayUtil.shiftForwardUntil(editorText, leftBrace.textRange.endOffset, "\n"), "\n")
    val end = CharArrayUtil.shiftBackwardUntil(editorText, rightBrace.textRange.startOffset, "\n")
    return if (end > start) listOf(TextRange(start, end + 1)) else emptyList()
  }
}
