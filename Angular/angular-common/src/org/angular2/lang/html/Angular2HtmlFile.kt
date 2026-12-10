// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.lang.html

import com.intellij.lang.javascript.config.JSConfig
import com.intellij.lang.javascript.config.JSConfigProvider
import com.intellij.lang.javascript.library.JSLibraryUtil
import com.intellij.lang.javascript.psi.JSControlFlowScope
import com.intellij.lang.javascript.psi.controlflow.JSControlFlowService
import com.intellij.lang.typescript.tsconfig.TypeScriptConfig
import com.intellij.lang.typescript.tsconfig.TypeScriptConfigService
import com.intellij.lang.typescript.tsconfig.TypeScriptConfigUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.FileViewProvider
import com.intellij.psi.impl.source.html.HtmlFileImpl
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.util.PsiUtilCore
import org.angular2.lang.Angular2PsiResolveSupport

class Angular2HtmlFile(viewProvider: FileViewProvider, fileElementType: IFileElementType)
  : HtmlFileImpl(viewProvider, fileElementType), JSControlFlowScope, JSConfigProvider {

  override fun isTopmostControlFlowScope(): Boolean = true

  override fun subtreeChanged() {
    super.subtreeChanged()
    JSControlFlowService.getService(project).resetControlFlow(this)
  }

  override fun getTSConfigGraphFile(): VirtualFile? =
    Angular2PsiResolveSupport.getInstance().findComponentClass(this)?.containingFile?.virtualFile

  override fun getJSConfig(): JSConfig? {
    val importGraphIncludedFile = Angular2PsiResolveSupport.getInstance().findComponentClass(this)?.containingFile
    if (importGraphIncludedFile == null) {
      if (PsiUtilCore.getVirtualFile(this)?.let { JSLibraryUtil.hasDirectoryInPath(it, JSLibraryUtil.NODE_MODULES, null) } != true) {
        return (TypeScriptConfigUtil.getParentConfigWithName(virtualFile, "tsconfig.app.json")
                ?: TypeScriptConfigUtil.getParentConfigWithName(virtualFile, TypeScriptConfig.TS_CONFIG_JSON))
          ?.let { TypeScriptConfigService.Provider.get(project).parseConfigFile(it) }
      }
      return null
    }
    return TypeScriptConfigUtil.getPreferableConfig(importGraphIncludedFile, false)
  }
}
