// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.blocks

import com.intellij.model.Pointer
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.framework.framework
import com.intellij.polySymbols.query.PolySymbolListSymbolsQueryParams
import com.intellij.polySymbols.query.PolySymbolQueryScopeContributor
import com.intellij.polySymbols.query.PolySymbolQueryScopeProviderRegistrar
import com.intellij.polySymbols.query.PolySymbolQueryStack
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.psi.PsiElement
import org.angular2.lang.Angular2LangUtil
import org.angular2.web.NG_BLOCKS

/**
 * Contributes the static Angular blocks in an Angular context.
 * The `@angular/core` version selects the blocks, with the rules of [Angular2LangUtil.getTemplateSyntax].
 */
internal class Angular2StaticBlocksQueryScopeContributor : PolySymbolQueryScopeContributor {

  override fun registerProviders(registrar: PolySymbolQueryScopeProviderRegistrar) {
    registrar
      .forAnywhere()
      .inContext { it.framework == Angular2LangUtil.ANGULAR_FRAMEWORK_ID }
      .contributeScopeProvider { _, location ->
        listOfNotNull(location?.let { Angular2StaticBlocksScope.forLocation(it) })
      }
  }
}

/**
 * The scope of the static Angular blocks of one version range of [Angular2BlocksVersion].
 * Each version range has one scope for the application lifetime. The scope builds its symbols on the first use.
 */
private class Angular2StaticBlocksScope(version: Angular2BlocksVersion) : PolySymbolScope {

  private val blocks: List<PolySymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) {
    buildAngular2StaticBlockSymbols(version)
  }

  override fun getSymbols(kind: PolySymbolKind, params: PolySymbolListSymbolsQueryParams, stack: PolySymbolQueryStack): List<PolySymbol> =
    if (kind == NG_BLOCKS) blocks else emptyList()

  override fun createPointer(): Pointer<Angular2StaticBlocksScope> =
    Pointer.hardPointer(this)

  companion object {
    private val scopes: Map<Angular2BlocksVersion, Angular2StaticBlocksScope> =
      Angular2BlocksVersion.entries.associateWith { Angular2StaticBlocksScope(it) }

    /**
     * Gives the scope of the `@angular/core` version of [location].
     * Without the package, the template syntax selects the blocks, so an `angular-template-syntax` context still gives blocks.
     */
    fun forLocation(location: PsiElement): Angular2StaticBlocksScope? {
      val version = PolyContext.getPackageVersion(Angular2LangUtil.ANGULAR_CORE, location)
      val blocksVersion = if (version != null)
        Angular2BlocksVersion.of(version)
      else
        Angular2BlocksVersion.of(Angular2LangUtil.getTemplateSyntax(location))
      return blocksVersion?.let { scopes[it] }
    }
  }
}
