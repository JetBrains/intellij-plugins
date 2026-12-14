// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider
import com.intellij.polySymbols.PolySymbolProperty
import com.intellij.polySymbols.js.types.JSTypeProperty
import com.intellij.polySymbols.js.types.TypeScriptSymbolTypeSupport
import com.intellij.polySymbols.utils.PolySymbolTypeSupport
import com.intellij.psi.PsiElement

/** Resolves the JS types of the static Angular symbols in the TypeScript syntax. */
internal class Angular2BackendStaticSymbolTypeSupport : Angular2StaticSymbolTypeSupport {
  override val typeSupport: PolySymbolTypeSupport
    get() = Angular2StaticSymbolTypeScriptSupport
}

/**
 * The static Angular symbols are not bound to a project.
 * So the type support takes the source of a type from the current type evaluation location, if there is one.
 */
private object Angular2StaticSymbolTypeScriptSupport : PolySymbolTypeSupport {

  override val typeProperty: PolySymbolProperty<*>
    get() = JSTypeProperty

  override fun resolve(types: List<PolySymbolTypeSupport.TypeReference>): Any? {
    val file = JSTypeEvaluationLocationProvider.typeEvaluationLocation?.containingFile?.originalFile
    val virtualFile = file?.virtualFile
    val typeSupport = if (virtualFile != null)
      TypeScriptSymbolTypeSupport(file.project, listOf(virtualFile))
    else
      TypeScriptSymbolTypeSupport.default
    return typeSupport.resolve(types)
  }

  override fun <T> withEvaluationLocation(location: PsiElement?, action: () -> T): T =
    TypeScriptSymbolTypeSupport.default.withEvaluationLocation(location, action)
}
