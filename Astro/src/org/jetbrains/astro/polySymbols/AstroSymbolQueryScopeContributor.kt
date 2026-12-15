// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.astro.polySymbols

import com.intellij.lang.javascript.psi.JSElement
import com.intellij.openapi.util.text.StringUtil
import com.intellij.patterns.StandardPatterns
import com.intellij.patterns.XmlPatterns
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.PolySymbolProperty
import com.intellij.polySymbols.framework.framework
import com.intellij.polySymbols.html.NAMESPACE_HTML
import com.intellij.polySymbols.js.NAMESPACE_JS
import com.intellij.polySymbols.query.PolySymbolQueryScopeContributor
import com.intellij.polySymbols.query.PolySymbolQueryScopeProviderRegistrar
import com.intellij.psi.css.CssElement
import com.intellij.psi.util.parentOfType
import com.intellij.psi.xml.XmlTag
import com.intellij.xml.util.HtmlUtil
import org.jetbrains.astro.AstroFramework
import org.jetbrains.astro.codeInsight.frontmatterScript
import org.jetbrains.astro.lang.AstroFileImpl
import org.jetbrains.astro.polySymbols.scope.astroAvailableComponentsScope
import org.jetbrains.astro.polySymbols.scope.astroFrontmatterScope
import org.jetbrains.astro.polySymbols.scope.astroNamespacedComponentsScope
import org.jetbrains.astro.polySymbols.scope.astroScriptDefineVarsScope
import org.jetbrains.astro.polySymbols.scope.astroStyleDefineVarsScope

val ASTRO_COMPONENTS: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "astro-components"]
val ASTRO_COMPONENT_PROPS: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "props"]

val UI_FRAMEWORK_COMPONENTS: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "ui-framework-components"]
val UI_FRAMEWORK_COMPONENT_PROPS: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "ui-framework-component-props"]
val UI_FRAMEWORK_COMPONENT_NAMESPACES: PolySymbolKind = PolySymbolKind[NAMESPACE_JS, "ui-framework-component-namespaces"]

val ASTRO_COMMON_DIRECTIVES: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "astro-common-directives"]
val ASTRO_CLIENT_DIRECTIVES: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "astro-client-directives"]
val ASTRO_STYLE_DIRECTIVES: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "astro-style-directives"]
val ASTRO_SCRIPT_STYLE_DIRECTIVES: PolySymbolKind = PolySymbolKind[NAMESPACE_HTML, "astro-script-style-directives"]

/**
 * Indicates the proximity of a component to the current Astro file context.
 */
object AstroProximityProperty : PolySymbolProperty<AstroProximity>("x-astro-proximity", AstroProximity::class.java)

class AstroSymbolQueryScopeContributor : PolySymbolQueryScopeContributor {
  override fun registerProviders(registrar: PolySymbolQueryScopeProviderRegistrar) {
    registrar
      .forAnywhere()
      .inContext { it.framework == AstroFramework.ID }
      .contributeScopeProvider { _, _ -> listOf(ASTRO_STATIC_SYMBOLS_SCOPE) }

    registrar
      .inFile(AstroFileImpl::class.java)
      .inContext { it.framework == AstroFramework.ID }
      .apply {
        // Default scopes
        forAnyPsiLocationInFile()
          .contributeScopeProvider {
            mutableListOf(astroFrontmatterScope(it.containingFile as AstroFileImpl),
                          astroAvailableComponentsScope(it.project))
          }

        // astroStyleDefineVarsScope
        forPsiLocation(CssElement::class.java)
          .contributeScopeProvider { location ->
            location.parentOfType<XmlTag>()
              ?.takeIf { StringUtil.equalsIgnoreCase(it.name, HtmlUtil.STYLE_TAG_NAME) }
              ?.let { listOf(astroStyleDefineVarsScope(it)) }
            ?: emptyList()
          }

        // astroScriptDefineVarsScope
        forPsiLocation(JSElement::class.java)
          .contributeScopeProvider { location ->
            location.parentOfType<XmlTag>()
              ?.takeIf { StringUtil.equalsIgnoreCase(it.name, HtmlUtil.SCRIPT_TAG_NAME) }
              ?.let { listOf(astroScriptDefineVarsScope(it)) }
            ?: emptyList()
          }

        // astroNamespacedComponentsScope
        forPsiLocation(XmlPatterns.xmlTag().withName(StandardPatterns.string().contains(".")))
          .inFile(AstroFileImpl::class.java)
          .contributeScopeProvider { element ->
            (element.containingFile as AstroFileImpl)
              .frontmatterScript()
              ?.let { listOf(astroNamespacedComponentsScope(it)) }
            ?: emptyList()
          }
      }
  }
}
