// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.structureView

import com.intellij.ide.structureView.StructureViewBuilder
import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.ide.util.treeView.smartTree.Filter
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.lang.PsiStructureViewFactory
import com.intellij.lang.javascript.psi.JSCommonTypeNames
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile

internal class ActionScriptStructureViewBuilderFactory : PsiStructureViewFactory {
  override fun getStructureViewBuilder(psiFile: PsiFile): StructureViewBuilder = object : TreeBasedStructureViewBuilder() {
    override fun createStructureViewModel(editor: Editor?): StructureViewModel = ActionScriptStructureViewModel(psiFile, editor)

    override fun isRootNodeShown(): Boolean = false
  }
}

private class ActionScriptStructureViewModel(root: PsiElement, editor: Editor?) : JSStructureViewModel(root, editor) {
  private val filters: Array<Filter> =
    super.getFilters().map { if (it is JSInheritedFromObjectFilter) ActionScriptInheritedFromObjectFilter(it) else it }.toTypedArray()

  override fun createRoot(root: PsiElement): JSStructureViewElementBase = ActionScriptStructureViewElement(root)

  override fun getFilters(): Array<Filter> = filters
}

/**
 * Finds the `Object` members by their class, because an ActionScript member has no namespace with the class name.
 */
private class ActionScriptInheritedFromObjectFilter(delegate: Filter) : Filter by delegate {
  override fun isVisible(treeNode: TreeElement): Boolean {
    if (treeNode !is JSStructureViewElementBase || !treeNode.isInherited) return true
    val parentClass = ActionScriptResolveUtil.findParent(treeNode.value) as? JSClass
    return parentClass?.qualifiedName != JSCommonTypeNames.OBJECT_CLASS_NAME
  }
}
