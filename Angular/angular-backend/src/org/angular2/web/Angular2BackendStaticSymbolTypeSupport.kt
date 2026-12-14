// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbolProperty
import com.intellij.polySymbols.completion.PolySymbolCodeCompletionItem
import com.intellij.polySymbols.html.attributes.HtmlAttributeValueSymbolTypeSupport
import com.intellij.polySymbols.js.types.JSTypeProperty
import com.intellij.polySymbols.js.types.TypeScriptSymbolTypeSupport
import com.intellij.polySymbols.utils.PolySymbolTypeSupport
import com.intellij.psi.PsiElement
import com.intellij.util.ThreeState

/** Resolves the JS types of the static Angular symbols in the TypeScript syntax. */
internal class Angular2BackendStaticSymbolTypeSupport : Angular2StaticSymbolTypeSupport {
  override val typeSupport: PolySymbolTypeSupport
    get() = Angular2StaticSymbolTypeScriptSupport
}

/**
 * The static Angular symbols are not bound to a project.
 * So the type support takes the source of a type from the current type evaluation location, if there is one.
 * The type support of an HTML attribute value does not need the source, so it is the default TypeScript type support.
 */
private object Angular2StaticSymbolTypeScriptSupport : HtmlAttributeValueSymbolTypeSupport {

  private val default: TypeScriptSymbolTypeSupport
    get() = TypeScriptSymbolTypeSupport.default

  override val typeProperty: PolySymbolProperty<*>
    get() = JSTypeProperty

  override fun resolve(types: List<PolySymbolTypeSupport.TypeReference>): Any? {
    val file = JSTypeEvaluationLocationProvider.typeEvaluationLocation?.containingFile?.originalFile
    val virtualFile = file?.virtualFile
    val typeSupport = if (virtualFile != null)
      TypeScriptSymbolTypeSupport(file.project, listOf(virtualFile))
    else
      default
    return typeSupport.resolve(types)
  }

  override fun <T> withEvaluationLocation(location: PsiElement?, action: () -> T): T =
    default.withEvaluationLocation(location, action)

  override fun isBoolean(symbol: PolySymbol, type: Any?): ThreeState =
    default.isBoolean(symbol, type)

  override fun createStringType(symbol: PolySymbol): Any? =
    default.createStringType(symbol)

  override fun createBooleanType(symbol: PolySymbol): Any? =
    default.createBooleanType(symbol)

  override fun createNumberType(symbol: PolySymbol): Any? =
    default.createNumberType(symbol)

  override fun createEnumType(symbol: PolySymbol, values: List<PolySymbolCodeCompletionItem>): Any? =
    default.createEnumType(symbol, values)

  override fun getEnumValues(symbol: PolySymbol, type: Any?): List<PolySymbolCodeCompletionItem>? =
    default.getEnumValues(symbol, type)

  override fun strictEnumValues(symbol: PolySymbol, type: Any?): Boolean =
    default.strictEnumValues(symbol, type)
}
