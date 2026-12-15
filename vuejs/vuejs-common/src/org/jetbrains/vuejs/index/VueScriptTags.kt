// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.index

import com.intellij.extapi.psi.StubBasedPsiElementBase
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.lang.javascript.psi.JSEmbeddedContent
import com.intellij.lang.javascript.psi.JSExecutionScope
import com.intellij.lang.javascript.psi.JSFile
import com.intellij.lang.javascript.psi.StubSafe
import com.intellij.lang.javascript.psi.util.stubSafeGetAttribute
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.impl.source.xml.stub.XmlTagStub
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.xml.XmlFile
import com.intellij.psi.xml.XmlTag
import com.intellij.util.asSafely
import com.intellij.xml.util.HtmlUtil.SCRIPT_TAG_NAME
import org.jetbrains.vuejs.codeInsight.SETUP_ATTRIBUTE_NAME
import org.jetbrains.vuejs.codeInsight.VAPOR_ATTRIBUTE_NAME
import org.jetbrains.vuejs.lang.VuePsiResolveSupport
import org.jetbrains.vuejs.lang.html.isVueFile
import org.jetbrains.vuejs.model.hasSrcReference
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract

const val VUE_FILE_EXTENSION: String = ".vue"

@StubSafe
fun findModule(element: PsiElement?, setup: Boolean): JSExecutionScope? =
  element
    ?.let { InjectedLanguageManager.getInstance(element.project) }
    ?.getTopLevelFile(element)
    ?.asSafely<XmlFile>()
    ?.let { findScriptTag(it, setup) }
    ?.let { tag ->
      if (tag.hasSrcReference() && !setup) {
        VuePsiResolveSupport.getInstance().resolveScriptSrcReference(tag).asSafely<JSFile>()
      }
      else {
        PsiTreeUtil.getStubChildOfType(tag, JSEmbeddedContent::class.java)
      }
    }

@StubSafe
fun findScriptTag(xmlFile: XmlFile, setup: Boolean): XmlTag? =
  findTopLevelVueTag(xmlFile, SCRIPT_TAG_NAME) {
    val isSetupScript = it.hasStubSafeAttribute(SETUP_ATTRIBUTE_NAME)
                        || it.hasStubSafeAttribute(VAPOR_ATTRIBUTE_NAME)

    setup == isSetupScript
  }

@StubSafe
private fun XmlTag.hasStubSafeAttribute(name: String): Boolean =
  if ((this as? StubBasedPsiElementBase<*>)?.greenStub != null) stubSafeGetAttribute(name) != null
  else getAttribute(name) != null

@StubSafe
@OptIn(ExperimentalContracts::class)
fun XmlTag?.isScriptSetupTag(): Boolean {
  contract {
    returns(true) implies (this@isScriptSetupTag != null)
  }
  return this != null
         && name == SCRIPT_TAG_NAME
         && (hasStubSafeAttribute(SETUP_ATTRIBUTE_NAME)
             || hasStubSafeAttribute(VAPOR_ATTRIBUTE_NAME))
}

@StubSafe
fun findTopLevelVueTag(xmlFile: XmlFile, tagName: String, accept: ((XmlTag) -> Boolean)? = null): XmlTag? {
  if (xmlFile.isVueFile) {
    var result: XmlTag? = null
    if (xmlFile is PsiFileImpl) {
      xmlFile.stub?.let { stub ->
        return stub.childrenStubs
          .asSequence()
          .mapNotNull { (it as? XmlTagStub<*>)?.psi }
          .find {
            it.localName.equals(tagName, ignoreCase = true)
            && accept?.invoke(it) != false
          }
      }
    }

    xmlFile.accept(object : VueFileVisitor() {
      override fun visitXmlTag(tag: XmlTag) {
        if (result == null
            && tag.localName.equals(tagName, ignoreCase = true)
            && accept?.invoke(tag) != false) {
          result = tag
        }
      }
    })
    return result
  }
  return null
}
