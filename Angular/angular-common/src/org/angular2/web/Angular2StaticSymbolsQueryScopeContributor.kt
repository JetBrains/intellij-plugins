// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.javascript.web.common.NodePackageVersion
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.framework.framework
import com.intellij.polySymbols.query.PolySymbolQueryScopeContributor
import com.intellij.polySymbols.query.PolySymbolQueryScopeProviderRegistrar
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.polySymbols.query.polySymbolScope
import com.intellij.psi.PsiElement
import com.intellij.util.text.SemVer
import org.angular2.lang.Angular2LangUtil
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.annotations.TestOnly

/**
 * Contributes the static Angular symbols other than the blocks in an Angular context.
 *
 * The `@angular/core` version selects the symbols of [buildAngular2StaticSymbols] with the rules of [Angular2StaticSymbolsVersion.of].
 * The symbols of [buildAngular2IonicSymbols] are available only with the `@ionic/angular` package.
 */
internal class Angular2StaticSymbolsQueryScopeContributor : PolySymbolQueryScopeContributor {

  override fun registerProviders(registrar: PolySymbolQueryScopeProviderRegistrar) {
    registrar
      .forAnywhere()
      .inContext { it.framework == Angular2LangUtil.ANGULAR_FRAMEWORK_ID }
      .contributeScopeProvider { _, location ->
        Angular2StaticSymbolScopes.forLocation(location)
      }
  }
}

/**
 * The `@angular/core` versions that change the static Angular symbols other than the blocks.
 * Each entry starts a version range at its [semVer], and the range ends at the next entry.
 */
internal enum class Angular2StaticSymbolsVersion(version: String) {
  V_2_0("2.0.0"),
  V_10_0("10.0.0"),
  V_16_0("16.0.0"),
  V_18_0("18.0.0"),
  V_19_0("19.0.0-next.4"),
  V_20_2("20.2.0-next.1");

  val semVer: SemVer = SemVer.parseFromText(version)!!

  companion object {
    /**
     * Gives the version range of the `@angular/core` [version].
     *
     * An installed version selects the newest range that starts at or below the version. A pre-release counts as lower than its release.
     * No version, a declared range that is not installed, and a version that is not valid SemVer count as 18.1.0,
     * as in [Angular2LangUtil.getTemplateSyntax]. A version below each range selects the first range.
     */
    fun of(version: NodePackageVersion?): Angular2StaticSymbolsVersion {
      val semVer = version?.semVer?.takeIf { version.isInstalled } ?: UNKNOWN_VERSION
      return entries.lastOrNull { it.semVer <= semVer } ?: entries.first()
    }

    private val UNKNOWN_VERSION: SemVer = SemVer.parseFromText("18.1.0")!!
  }
}

/**
 * The scopes of the static Angular symbols other than the blocks.
 * Each scope exists once for the application lifetime, and it builds its symbols on the first use.
 */
@ApiStatus.Internal
object Angular2StaticSymbolScopes {

  /**
   * The scope of each version range.
   * One scope holds all symbols of a version range, because the query gives a lower completion proximity to each next scope.
   */
  private val versionScopes: Map<Angular2StaticSymbolsVersion, PolySymbolScope> = Angular2StaticSymbolsVersion.entries.associateWith { version ->
    polySymbolScope {
      provides(ANGULAR_STATIC_SYMBOL_KINDS)
      requiresResolve(false)
      initialize { addAll(buildAngular2StaticSymbols(version)) }
    }
  }

  private val ionicScope: PolySymbolScope = polySymbolScope {
    provides(IONIC_SYMBOL_KINDS)
    requiresResolve(false)
    initialize { addAll(buildAngular2IonicSymbols()) }
  }

  /** The scopes of each version range, without and with the Ionic scope. */
  private val scopeLists: Map<Angular2StaticSymbolsVersion, Pair<List<PolySymbolScope>, List<PolySymbolScope>>> =
    versionScopes.mapValues { (_, scope) -> Pair(listOf(scope), listOf(scope, ionicScope)) }

  internal fun forLocation(location: PsiElement?): List<PolySymbolScope> {
    val version = Angular2StaticSymbolsVersion.of(location?.let { PolyContext.getPackageVersion(Angular2LangUtil.ANGULAR_CORE, it) })
    val scopes = scopeLists.getValue(version)
    return if (location != null && PolyContext.getPackageVersion(Angular2LangUtil.IONIC_ANGULAR, location) != null) scopes.second else scopes.first
  }

  /**
   * Builds new instances of all static Angular symbols other than the blocks.
   * The scopes do not use the result.
   */
  @TestOnly
  fun buildAllSymbolsForTests(): List<List<PolySymbol>> =
    Angular2StaticSymbolsVersion.entries.map { buildAngular2StaticSymbols(it) } + listOf(buildAngular2IonicSymbols())

  /**
   * Gives all scopes of the static Angular symbols other than the blocks, after they built their symbols.
   */
  @TestOnly
  fun getAllScopesForTests(): List<PolySymbolScope> {
    val scopes = versionScopes.values + ionicScope
    // A pointer needs the symbols, so it makes each scope build them.
    scopes.forEach { it.createPointer() }
    return scopes
  }
}
