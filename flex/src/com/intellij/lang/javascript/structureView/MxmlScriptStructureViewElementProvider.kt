// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.structureView

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.impl.xml.XmlTagTreeElement
import com.intellij.ide.structureView.xml.XmlStructureViewElementProvider
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.lang.javascript.flex.FlexSupportLoader
import com.intellij.lang.javascript.flex.XmlBackedJSClassImpl
import com.intellij.lang.javascript.psi.JSFile
import com.intellij.psi.PsiLanguageInjectionHost
import com.intellij.psi.impl.source.resolve.reference.impl.providers.FileReferenceUtil
import com.intellij.psi.xml.XmlTag

/**
 * Shows the ActionScript declarations of a `Script` tag, also when the tag has a `source` attribute.
 */
internal class MxmlScriptStructureViewElementProvider : XmlStructureViewElementProvider {
  override fun createCustomXmlTagTreeElement(tag: XmlTag): StructureViewTreeElement? {
    if (tag.localName != XmlBackedJSClassImpl.SCRIPT_TAG_NAME ||
        !FlexSupportLoader.isLanguageNamespace(tag.namespace) ||
        !FlexSupportLoader.isFlexMxmFile(tag.containingFile)) {
      return null
    }
    return MxmlScriptTreeElement(tag)
  }
}

private class MxmlScriptTreeElement(private val tag: XmlTag) : StructureViewTreeElement by XmlTagTreeElement(tag) {
  override fun getChildren(): Array<out TreeElement> {
    if (!tag.isValid) return TreeElement.EMPTY_ARRAY
    val script = findSourceFile() ?: findInjectedFile() ?: return TreeElement.EMPTY_ARRAY
    return ActionScriptStructureViewElement(script).children
  }

  private fun findSourceFile(): JSFile? {
    val value = tag.getAttribute(XmlBackedJSClassImpl.SOURCE_ATTR)?.valueElement ?: return null
    return FileReferenceUtil.findFile(value) as? JSFile
  }

  private fun findInjectedFile(): JSFile? {
    val manager = InjectedLanguageManager.getInstance(tag.project)
    var result: JSFile? = null
    for (child in tag.value.children) {
      if (child is PsiLanguageInjectionHost) {
        manager.enumerate(child) { injectedPsi, _ -> if (injectedPsi is JSFile) result = injectedPsi }
      }
    }
    return result
  }
}
