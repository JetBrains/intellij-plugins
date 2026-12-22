// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang

import com.intellij.lang.javascript.JSInjectionBracesUtil
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.stubs.JSImplicitElement
import com.intellij.lang.javascript.psi.types.JSTypeSubstitutor
import com.intellij.openapi.components.service
import com.intellij.openapi.util.Pair
import com.intellij.psi.PsiElement
import com.intellij.psi.xml.XmlTag
import com.intellij.util.NullableFunction
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.vuejs.lang.expr.VueJSLanguage
import org.jetbrains.vuejs.lang.html.psi.VueRefAttribute

/**
 * The resolve that the Vue PSI asks for.
 *
 * The basic Vue plugin owns the Vue PSI, and the full Vue plugin owns the Vue model. The default implementation
 * resolves nothing, so the PSI works without the model, for example in JetBrains Focus.
 * The full Vue plugin overrides the service.
 */
@ApiStatus.Internal
interface VuePsiResolveSupport {

  /** Resolves the `src` attribute of the `<script>` tag [tag]. */
  fun resolveScriptSrcReference(tag: XmlTag): PsiElement?

  /** Builds the type of the default export of the `<script setup>` content [module]. */
  fun buildScriptSetupModuleType(module: PsiElement): JSType?

  /** Finds the declaration in `<script setup>` that the `ref` attribute [attribute] names with [name]. */
  fun findScriptSetupRefElement(attribute: VueRefAttribute, name: String): JSImplicitElement?

  /** Resolves the type of the tag that holds the `ref` attribute [attribute]. */
  fun resolveRefTagType(attribute: VueRefAttribute): JSType?

  /** Infers the type arguments of the generic component of the tag [tag] from its attributes. */
  fun getTypeSubstitutorForGenerics(tag: XmlTag): JSTypeSubstitutor?

  /** Finds the type of the slot props of the slot directive around [context]. */
  fun getSlotTypeFromContext(context: PsiElement): JSType?

  /**
   * Gives the start and the end delimiters of an interpolation at [context], or `null` if Vue does not interpolate there.
   * The default gives the standard delimiters. The full Vue plugin also finds the custom delimiters of the Vue configuration.
   */
  fun getInterpolationDelimiters(context: PsiElement): Pair<String, String>?

  companion object {
    @JvmStatic
    fun getInstance(): VuePsiResolveSupport = service()
  }
}

internal class VueDefaultPsiResolveSupport : VuePsiResolveSupport {
  override fun resolveScriptSrcReference(tag: XmlTag): PsiElement? = null

  override fun buildScriptSetupModuleType(module: PsiElement): JSType? = null

  override fun findScriptSetupRefElement(attribute: VueRefAttribute, name: String): JSImplicitElement? = null

  override fun resolveRefTagType(attribute: VueRefAttribute): JSType? = null

  override fun getTypeSubstitutorForGenerics(tag: XmlTag): JSTypeSubstitutor? = null

  override fun getSlotTypeFromContext(context: PsiElement): JSType? = null

  override fun getInterpolationDelimiters(context: PsiElement): Pair<String, String>? =
    DEFAULT_DELIMITERS_FACTORY.`fun`(context)
}

private val DEFAULT_DELIMITERS_FACTORY: NullableFunction<PsiElement, Pair<String, String>> =
  JSInjectionBracesUtil.delimitersFactory(VueJSLanguage.id) { _, _ -> null }
