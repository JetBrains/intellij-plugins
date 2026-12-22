// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.clones.languagescope

import com.intellij.lang.LighterAST
import com.intellij.lang.LighterASTTokenNode
import com.intellij.lang.actionscript.ActionScriptElementTypes
import com.intellij.lang.javascript.ActionScriptFileType
import com.intellij.lang.javascript.JSTokenTypes
import com.intellij.openapi.fileTypes.FileTypeRegistry
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.psi.util.PsiTreeUtil
import com.jetbrains.clones.structures.TextClone
import com.jetbrains.clones.structures.TextFragment

internal class ActionScriptDuplicateScope : JSBaseDuplicateScope("ActionScript") {
  override fun isDuplicateFileAcceptable(file: VirtualFile): Boolean {
    return FileTypeRegistry.getInstance().isFileOfType(file, ActionScriptFileType.INSTANCE)
  }

  /**
   * Anonymizes the name of a class, so two classes with the same body are duplicates.
   */
  override fun isAnonymized(ast: LighterAST, node: LighterASTTokenNode): Boolean {
    if (node.tokenType == JSTokenTypes.IDENTIFIER && ast.getParent(node)?.tokenType == ActionScriptElementTypes.ACTIONSCRIPT_CLASS) {
      return true
    }
    return super.isAnonymized(ast, node)
  }

  override fun processDuplicate(project: Project, textClone: TextClone): TextClone? {
    val filtered = super.processDuplicate(project, textClone) ?: return null

    val alignedMain = alignBraces(project, filtered.main)
    if (filtered.main == alignedMain) return filtered
    val alignedDuplicates = filtered.duplicates.map { alignBraces(project, it) }
    return TextClone(alignedMain, alignedDuplicates)
  }

  private fun alignBraces(project: Project, fragment: TextFragment): TextFragment {
    val file = PsiManager.getInstance(project).findFile(fragment.file) ?: return fragment
    val firstDuplicateElement = file.findElementAt(fragment.range.startOffset) ?: return fragment
    val classElement = PsiTreeUtil.findFirstParent(firstDuplicateElement) { it?.node?.elementType == ActionScriptElementTypes.ACTIONSCRIPT_CLASS }
    val firstClassElement = generateSequence(classElement?.firstChild) { it.nextSibling }.firstOrNull { !it.textRange.isEmpty }
    if (firstClassElement == null) return fragment
    return if (firstDuplicateElement.textRange in firstClassElement.textRange) {
      TextFragment(fragment.file, classElement!!.textRange)
    }
    else {
      fragment
    }
  }
}