// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex

import com.intellij.lang.javascript.JavascriptLanguage
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector
import com.intellij.lang.javascript.flex.FlexSupportLoader
import com.intellij.lang.javascript.psi.JSNamedElement
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.module.Module
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.ScopeOptimizer
import com.intellij.psi.search.SearchScope

/**
 * Separates the usages of ActionScript and JavaScript.
 * A dynamic reference in a file of one language can have the name of a declaration of the other language.
 */
internal class ActionScriptUseScopeOptimizer : ScopeOptimizer {
  override fun getRestrictedUseScope(element: PsiElement): SearchScope? {
    if (element !is JSNamedElement) return null
    return SameLanguageScope(element.project, ActionScriptDialectDetector.isActionScript(element))
  }
}

private class SameLanguageScope(project: Project, private val isActionScript: Boolean) : GlobalSearchScope(project) {
  override fun contains(file: VirtualFile): Boolean {
    if (FlexSupportLoader.isMxmlOrFxgFile(file)) return isActionScript
    val language = (file.fileType as? LanguageFileType)?.language
    if (language == null || !language.isKindOf(JavascriptLanguage)) return true
    return language.isKindOf(FlexSupportLoader.ECMA_SCRIPT_L4) == isActionScript
  }

  override fun isSearchInModuleContent(aModule: Module): Boolean = true

  override fun isSearchInLibraries(): Boolean = true

  override fun equals(other: Any?): Boolean = other is SameLanguageScope && other.isActionScript == isActionScript && other.project == project

  override fun calcHashCode(): Int = isActionScript.hashCode()
}
