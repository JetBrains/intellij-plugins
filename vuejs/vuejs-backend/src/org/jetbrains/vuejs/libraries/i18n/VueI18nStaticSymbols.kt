// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.libraries.i18n

import com.intellij.javascript.web.common.NODE_PACKAGES
import com.intellij.javascript.web.common.NodePackageVersion
import com.intellij.polySymbols.context.PolyContextPackage
import com.intellij.polySymbols.html.HTML_ATTRIBUTES
import com.intellij.polySymbols.html.HTML_ATTRIBUTE_VALUES
import com.intellij.polySymbols.html.PolySymbolHtmlAttributeValue.Type
import com.intellij.polySymbols.js.types.TypeScriptSymbolTypeSupport
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.polySymbols.query.polySymbolScope
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolLibrary
import com.intellij.polySymbols.web.staticSymbols.staticWebSymbols
import org.jetbrains.vuejs.web.VUE_TOP_LEVEL_ELEMENTS
import org.jetbrains.vuejs.web.VueFramework
import org.jetbrains.vuejs.web.VueSymbolsDocBundle

/** The `vue-i18n` package. Its dependency enables the static symbols of [VUE_I18N_SCOPE]. */
internal val VUE_I18N_PACKAGE: PolyContextPackage<NodePackageVersion> = NODE_PACKAGES.pkg("vue-i18n")

private val VUE_I18N_LIBRARY: StaticWebSymbolLibrary = StaticWebSymbolLibrary(
  name = "vue-i18n",
  bundle = VueSymbolsDocBundle.bundle,
  framework = VueFramework.ID,
  docHideIcon = true,
  versionPackage = VUE_I18N_PACKAGE,
  // Without a type support, the platform takes each plain attribute for an HTML boolean attribute.
  typeSupport = { TypeScriptSymbolTypeSupport.default },
)

/**
 * The scope of the static symbols of `vue-i18n`: the `<i18n>` top-level block of a Vue file.
 */
internal val VUE_I18N_SCOPE: PolySymbolScope = polySymbolScope {
  provides(VUE_TOP_LEVEL_ELEMENTS)
  requiresResolve(false)
  initialize {
    addAll(staticWebSymbols {
      library(VUE_I18N_LIBRARY) {
        VUE_TOP_LEVEL_ELEMENTS {
          symbol("i18n") {
            description("vue-i18n.top-element.i18n")
            docUrl("https://kazupon.github.io/vue-i18n/guide/sfc.html#basic-usage")
            HTML_ATTRIBUTES {
              symbol("lang") {
                description("vue-i18n.top-element.i18n.attribute.lang")
                docUrl("https://kazupon.github.io/vue-i18n/guide/sfc.html#basic-usage")
                attributeValue(type = Type.ENUM)
                HTML_ATTRIBUTE_VALUES {
                  symbol("json")
                  symbol("yaml")
                }
              }
              symbol("locale")
              symbol("src")
            }
          }
        }
      }
    })
  }
}
