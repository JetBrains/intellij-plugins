// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.psi

import com.intellij.lang.javascript.psi.ecmal4.JSAttribute
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.lang.javascript.psi.ecmal4.impl.JSAttributeNameValuePairImpl
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiElement

/**
 * Finds the source of a metadata tag, such as `[Style]`, of a class in a compiled library.
 */
object ActionScriptMetadataNavigation {
  /** The values with these names can differ between the library and its source. */
  private val IGNORED_VALUES = setOf("theme")

  @JvmStatic
  fun getNavigationElement(element: PsiElement): PsiElement = when (element) {
    is JSAttribute -> findSourceAttribute(element) ?: element.navigationElement
    is JSAttributeNameValuePair -> findSourceValue(element) ?: element.navigationElement
    else -> element.navigationElement
  }

  private fun findSourceValue(pair: JSAttributeNameValuePair): PsiElement? {
    val sourceAttribute = findSourceAttribute(pair.parent as? JSAttribute ?: return null) ?: return null
    return sourceAttribute.values.find { it.name == pair.name } ?: sourceAttribute
  }

  private fun findSourceAttribute(attribute: JSAttribute): JSAttribute? {
    val jsClass = attribute.parent?.parent as? JSClass ?: return null
    val sourceClass = ActionScriptPsiImplUtil.findTopLevelNavigatableElement(jsClass)
    if (sourceClass === jsClass) return null

    var result: JSAttribute? = null
    ActionScriptResolveUtil.processMetaAttributesForClass(sourceClass, object : ActionScriptResolveUtil.MetaDataProcessor {
      override fun process(jsAttribute: JSAttribute): Boolean {
        if (!isSameMetadata(attribute, jsAttribute)) return true
        result = jsAttribute
        return false
      }

      override fun handleOtherElement(el: PsiElement?, context: PsiElement?, continuePassElement: Ref<PsiElement>?): Boolean = true
    })
    return result
  }

  private fun isSameMetadata(attribute1: JSAttribute, attribute2: JSAttribute): Boolean =
    attribute1.name == attribute2.name &&
    attribute1.values.size == attribute2.values.size &&
    attribute1.values.all { value ->
      value.name in IGNORED_VALUES || attribute2.values.any { JSAttributeNameValuePairImpl.areEquivalent(value, it) }
    }
}
