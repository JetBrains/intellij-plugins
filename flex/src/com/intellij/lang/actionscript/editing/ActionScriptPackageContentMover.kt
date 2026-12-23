// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.editing

import com.intellij.codeInsight.editorActions.moveUpDown.LineMover
import com.intellij.lang.javascript.psi.JSFunctionExpression
import com.intellij.lang.javascript.psi.JSSourceElement
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil

/**
 * Moves the declarations of a package by line, for example one metadata tag of a class.
 */
internal class ActionScriptPackageContentMover : LineMover() {
  override fun checkAvailable(editor: Editor, file: PsiFile, info: MoveInfo, down: Boolean): Boolean {
    if (!isPackageContent(editor, file)) return false
    return super.checkAvailable(editor, file, info, down)
  }

  private fun isPackageContent(editor: Editor, file: PsiFile): Boolean {
    val offset = editor.document.getLineStartOffset(getLineRangeFromSelection(editor).startLine)
    var leaf = file.findElementAt(offset) ?: return false
    if (leaf is PsiWhiteSpace) leaf = PsiTreeUtil.nextLeaf(leaf) ?: return false
    if (leaf is PsiComment) return false
    val sourceElement = PsiTreeUtil.findFirstParent(leaf) { it is JSSourceElement && it !is JSFunctionExpression }
    return sourceElement?.parent is JSPackageStatement
  }
}
