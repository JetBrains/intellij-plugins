// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.html.psi.impl

import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.types.JSRecordTypeImpl
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory
import com.intellij.lang.javascript.psi.types.recordImpl.PropertySignatureImpl
import com.intellij.openapi.util.io.FileUtil
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.html.HtmlFileImpl
import com.intellij.psi.util.elementType
import org.jetbrains.vuejs.codeInsight.toAsset
import org.jetbrains.vuejs.lang.LangMode
import org.jetbrains.vuejs.lang.VuePsiResolveSupport
import org.jetbrains.vuejs.lang.html.VueFile
import org.jetbrains.vuejs.lang.html.VueFileElementType
import org.jetbrains.vuejs.lang.html.lexer.VueLangModeMarkerElementType
import org.jetbrains.vuejs.lang.html.stub.impl.VueFileStubImpl

class VueFileImpl(viewProvider: FileViewProvider) : HtmlFileImpl(viewProvider, VueFileElementType.INSTANCE), VueFile {
  override fun getStub(): VueFileStubImpl? = super.getStub() as VueFileStubImpl?

  override val langMode: LangMode
    get() {
      val stub = stub
      if (stub != null) {
        return stub.langMode
      }

      val astMarker = lastChild?.elementType
      return if (astMarker is VueLangModeMarkerElementType) astMarker.langMode else LangMode.DEFAULT
    }

  override fun getDefaultExportedName(): String = toAsset(FileUtil.getNameWithoutExtension(name), true)

  override fun buildModuleType(module: PsiElement): JSType? {
    if (module is VueFile) {
      val defaultProperty = PropertySignatureImpl("default", null, true, true, module)
      return JSRecordTypeImpl(JSTypeSourceFactory.createTypeSource(module, true), listOf(defaultProperty))
    }
    else if (module !is VueScriptSetupEmbeddedContentImpl) {
      return null
    }

    return VuePsiResolveSupport.getInstance().buildScriptSetupModuleType(module)
  }
}
