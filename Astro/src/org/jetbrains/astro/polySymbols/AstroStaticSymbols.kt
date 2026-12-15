// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.astro.polySymbols

import com.intellij.javascript.web.common.NODE_PACKAGES
import com.intellij.lang.javascript.frameworks.JSXmlAttributePathUtil.ROOT_DIRECTORIES_KIND
import com.intellij.polySymbols.PolySymbol.Priority
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.html.HTML_ATTRIBUTES
import com.intellij.polySymbols.html.HTML_ATTRIBUTE_VALUES
import com.intellij.polySymbols.html.HTML_ELEMENTS
import com.intellij.polySymbols.html.PolySymbolHtmlAttributeValue.Kind
import com.intellij.polySymbols.html.PolySymbolHtmlAttributeValue.Type
import com.intellij.polySymbols.js.types.TypeScriptSymbolTypeSupport
import com.intellij.polySymbols.query.PolySymbolNameConversionRules
import com.intellij.polySymbols.query.PolySymbolNameConverter
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.polySymbols.query.polySymbolScope
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbol
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolBuilder
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolKindBuilder
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolLibrary
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolsResolver.Reference
import com.intellij.polySymbols.web.staticSymbols.items
import com.intellij.polySymbols.web.staticSymbols.staticWebSymbols
import org.jetbrains.astro.AstroFramework
import org.jetbrains.astro.AstroIcons

private val ASTRO_LIBRARY: StaticWebSymbolLibrary = StaticWebSymbolLibrary(
  name = "astro",
  bundle = AstroSymbolsDocBundle.bundle,
  framework = AstroFramework.ID,
  icon = AstroIcons.Astro,
  docHideIcon = true,
  versionPackage = NODE_PACKAGES.pkg("astro"),
  // Without a type support, the platform takes each plain attribute for an HTML boolean attribute.
  typeSupport = { TypeScriptSymbolTypeSupport.default },
)

/**
 * The scope of the static Astro symbols: the component elements, the directives and the `pages` route directory.
 */
internal val ASTRO_STATIC_SYMBOLS_SCOPE: PolySymbolScope = polySymbolScope {
  provides(HTML_ELEMENTS, HTML_ATTRIBUTES, ASTRO_COMMON_DIRECTIVES, ASTRO_CLIENT_DIRECTIVES, ASTRO_STYLE_DIRECTIVES,
           ASTRO_SCRIPT_STYLE_DIRECTIVES, ROOT_DIRECTORIES_KIND)
  requiresResolve(false)
  initialize { addAll(buildAstroStaticSymbols()) }
}

/** Keeps the names of the UI framework components after a namespace, such as `Foo` in `<ui.Foo>`, as they are. */
private val AS_IS_COMPONENT_NAMES: PolySymbolNameConversionRules = PolySymbolNameConverter { listOf(it) }.let { asIs ->
  PolySymbolNameConversionRules.builder()
    .addCanonicalNamesRule(UI_FRAMEWORK_COMPONENTS, asIs)
    .addMatchNamesRule(UI_FRAMEWORK_COMPONENTS, asIs)
    .addCompletionVariantsRule(UI_FRAMEWORK_COMPONENTS, asIs)
    .build()
}

private fun buildAstroStaticSymbols(): List<StaticWebSymbol> = staticWebSymbols {
  library(ASTRO_LIBRARY) {
    HTML_ELEMENTS {
      symbol("Astro component") {
        pattern {
          group {
            items(ASTRO_COMPONENTS)
            symbolReference("Astro component")
          }
        }
        exclusiveFor(HTML_ATTRIBUTES)
        HTML_ATTRIBUTES {
          componentProperty(ASTRO_COMPONENT_PROPS)
        }
      }
      symbol("UI Framework component") {
        pattern {
          group {
            oneOf {
              branch {
                group {
                  items(UI_FRAMEWORK_COMPONENTS)
                  symbolReference("UI Framework component")
                }
              }
              branch {
                group {
                  items(UI_FRAMEWORK_COMPONENT_NAMESPACES)
                  symbolReference()
                  optionalRepeating {
                    items(Reference(UI_FRAMEWORK_COMPONENTS, nameConversionRules = listOf(AS_IS_COMPONENT_NAMES)))
                    literal(".")
                    completionPopup()
                    symbolReference()
                  }
                }
              }
            }
          }
        }
        exclusiveFor(HTML_ATTRIBUTES)
        HTML_ATTRIBUTES {
          componentProperty(UI_FRAMEWORK_COMPONENT_PROPS)
          clientDirective()
        }
      }
      symbol("style") {
        extension()
        HTML_ATTRIBUTES {
          directiveGroup("Astro Style Directive", ASTRO_STYLE_DIRECTIVES)
        }
      }
      symbol("Script or Style") {
        extension()
        regexPattern("style|script")
        HTML_ATTRIBUTES {
          directiveGroup("Astro Script or Style Directive", ASTRO_SCRIPT_STYLE_DIRECTIVES)
        }
      }
      symbol("Fragment") {
        description("astro.element.fragment")
        docUrl("https://docs.astro.build/en/core-concepts/astro-syntax/#fragments--multiple-elements")
      }
      symbol("slot") {
        description("astro.element.slot")
        docUrl("https://docs.astro.build/en/core-concepts/astro-components/#slots")
        priority(Priority.LOW)
        // The standard HTML `slot` element gives the completion item. This symbol adds the documentation and the attributes.
        hideFromCompletion()
        HTML_ATTRIBUTES {
          symbol("name") {
            description("astro.element.slot.attribute.name")
            priority(Priority.HIGHEST)
            attributeValue(kind = Kind.PLAIN, type = Type.STRING, required = false, langType = "string")
          }
        }
      }
    }
    HTML_ATTRIBUTES {
      directiveGroup("Astro Common Directive", ASTRO_COMMON_DIRECTIVES) {
        attributeValue(type = Type.OF_MATCH)
      }
      clientDirective()
    }
    ASTRO_COMMON_DIRECTIVES {
      directive("class:list", "classlist") {
        type("Array<string|Record<string,boolean>|Set<string>|Array<any>>")
        attributeValue(kind = Kind.EXPRESSION, required = true)
      }
      directive("set:html", "sethtml") {
        type("string | Promise<string> | Promise<Response>")
        attributeValue(kind = Kind.EXPRESSION, required = true)
      }
      directive("set:text", "settext") {
        type("string")
        attributeValue(kind = Kind.EXPRESSION, required = true)
      }
      directive("is:raw", "israw") {
        priority(Priority.LOW)
        attributeValue(kind = Kind.NO_VALUE)
      }
    }
    ASTRO_CLIENT_DIRECTIVES {
      directive("load", "clientload") {
        hydrationSections("load")
        attributeValue(kind = Kind.NO_VALUE)
      }
      directive("idle", "clientidle") {
        hydrationSections("idle")
        attributeValue(kind = Kind.NO_VALUE)
      }
      directive("visible", "clientvisible") {
        hydrationSections("visible")
        attributeValue(kind = Kind.NO_VALUE)
      }
      directive("media", "clientmedia") {
        hydrationSections("media")
        attributeValue(kind = Kind.PLAIN)
      }
      directive("only", "clientmedia") {
        hydrationSections("only")
        attributeValue(kind = Kind.PLAIN, type = Type.ENUM)
        HTML_ATTRIBUTE_VALUES {
          symbol("react")
          symbol("preact")
          symbol("svelte")
          symbol("vue")
          symbol("solid-js")
        }
      }
    }
    ASTRO_STYLE_DIRECTIVES {
      directive("is:global", "isglobal") {
        descriptionSection("astro.section.related", "astro.directive.is:global.related")
        attributeValue(kind = Kind.NO_VALUE)
      }
    }
    ASTRO_SCRIPT_STYLE_DIRECTIVES {
      directive("is:inline", "isinline") {
        descriptionSection("astro.section.related", "astro.directive.is:inline.related")
        attributeValue(kind = Kind.NO_VALUE)
      }
      directive("define:vars", "definevars") {
        type("Record<string,any>")
        attributeValue(kind = Kind.EXPRESSION)
      }
    }
    ROOT_DIRECTORIES_KIND {
      symbol("pages")
    }
  }
}

/** Adds the attribute that matches a property of a component of the [propsKind]. Its value has the type of the property. */
private fun StaticWebSymbolKindBuilder.componentProperty(propsKind: PolySymbolKind) {
  symbol("Component property") {
    pattern {
      group {
        items(propsKind)
        symbolReference("Component property")
      }
    }
    attributeValue(type = Type.OF_MATCH)
  }
}

/** Adds the `client:*` attributes, which match the [ASTRO_CLIENT_DIRECTIVES]. */
private fun StaticWebSymbolKindBuilder.clientDirective() {
  symbol("Astro Client Directive") {
    description("astro.attribute.client-directive")
    docUrl("$DIRECTIVES_URL#client-directives")
    pattern {
      group {
        items(ASTRO_CLIENT_DIRECTIVES)
        literal("client:")
        completionPopup()
        symbolReference()
      }
    }
  }
}

/** Adds the attributes that match the directives of the [directivesKind]. */
private fun StaticWebSymbolKindBuilder.directiveGroup(
  name: String,
  directivesKind: PolySymbolKind,
  configure: StaticWebSymbolBuilder.() -> Unit = {},
) {
  symbol(name) {
    pattern {
      group {
        items(directivesKind)
        symbolReference(name)
      }
    }
    configure()
  }
}

/** Adds a directive. Its documentation is at the [anchor] of the directives reference. */
private fun StaticWebSymbolKindBuilder.directive(name: String, anchor: String, configure: StaticWebSymbolBuilder.() -> Unit) {
  symbol(name) {
    description("astro.directive.$name")
    docUrl("$DIRECTIVES_URL#$anchor")
    configure()
  }
}

/** Adds the "Priority" and "Useful for" sections of a client directive. */
private fun StaticWebSymbolBuilder.hydrationSections(name: String) {
  descriptionSection("astro.section.priority", "astro.directive.$name.priority")
  descriptionSection("astro.section.useful-for", "astro.directive.$name.useful-for")
}

private const val DIRECTIVES_URL: String = "https://docs.astro.build/en/reference/directives-reference/"
