// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.polySymbols.PolySymbol.Priority
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.css.CSS_CLASSES
import com.intellij.polySymbols.css.CSS_PROPERTIES
import com.intellij.polySymbols.css.CSS_PSEUDO_ELEMENTS
import com.intellij.polySymbols.css.NAMESPACE_CSS
import com.intellij.polySymbols.html.HTML_ATTRIBUTES
import com.intellij.polySymbols.html.HTML_ATTRIBUTE_VALUES
import com.intellij.polySymbols.html.HTML_ELEMENTS
import com.intellij.polySymbols.html.PolySymbolHtmlAttributeValue.Kind
import com.intellij.polySymbols.html.PolySymbolHtmlAttributeValue.Type
import com.intellij.polySymbols.js.JS_EVENTS
import com.intellij.polySymbols.js.JS_PROPERTIES
import com.intellij.polySymbols.js.NAMESPACE_JS
import com.intellij.polySymbols.patterns.AlternativesBuilder
import com.intellij.polySymbols.patterns.PolySymbolPatternBuilder
import com.intellij.polySymbols.query.PolySymbolNameConversionRules
import com.intellij.polySymbols.query.PolySymbolNameConverter
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbol
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolBuilder
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolKindBuilder
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolsResolver
import com.intellij.polySymbols.web.staticSymbols.items
import com.intellij.polySymbols.web.staticSymbols.staticWebSymbols
import org.angular2.web.Angular2StaticSymbolLibrary.ANGULAR
import org.angular2.web.Angular2StaticSymbolLibrary.ANGULAR_CORE
import org.angular2.web.Angular2StaticSymbolLibrary.ANGULAR_HACKS
import org.angular2.web.Angular2StaticSymbolLibrary.HAMMERJS
import org.angular2.web.Angular2StaticSymbolLibrary.IONIC_ANGULAR
import org.angular2.web.Angular2StaticSymbolsVersion.V_10_0
import org.angular2.web.Angular2StaticSymbolsVersion.V_16_0
import org.angular2.web.Angular2StaticSymbolsVersion.V_18_0
import org.angular2.web.Angular2StaticSymbolsVersion.V_19_0
import org.angular2.web.Angular2StaticSymbolsVersion.V_20_2
import java.util.Locale

internal val NG_IMPLICIT_FIELD_USAGES: PolySymbolKind = PolySymbolKind[NAMESPACE_JS, "implicit-field-through-initializer-method-call-usages"]

private val JS_PARAMETERS: PolySymbolKind = PolySymbolKind[NAMESPACE_JS, "parameters"]
private val CSS_CLASS_LIST: PolySymbolKind = PolySymbolKind[NAMESPACE_CSS, "class-list"]
private val CSS_UNITS: Array<PolySymbolKind> = arrayOf(
  PolySymbolKind[NAMESPACE_CSS, "length-units"],
  PolySymbolKind[NAMESPACE_CSS, "time-units"],
  PolySymbolKind[NAMESPACE_CSS, "angle-units"],
  PolySymbolKind[NAMESPACE_CSS, "resolution-units"],
  PolySymbolKind[NAMESPACE_CSS, "frequency-units"],
  PolySymbolKind[NAMESPACE_CSS, "flex-units"],
)

/**
 * The kinds of the symbols of [buildAngular2StaticSymbols].
 * A new kind of a symbol that a library adds directly must also be in this list.
 */
internal val ANGULAR_STATIC_SYMBOL_KINDS: List<PolySymbolKind> = listOf(
  HTML_ELEMENTS, HTML_ATTRIBUTES, JS_EVENTS, CSS_PSEUDO_ELEMENTS, NG_PROPERTY_BINDINGS, NG_EVENT_BINDINGS, NG_CUSTOM_EVENTS,
  NG_CUSTOM_PROPERTY, NG_TEMPLATE_BINDING_KEYWORDS, NG_COMPONENT_LIFECYCLE_HOOKS, NG_IMPLICIT_FIELD_USAGES, NG_DIRECTIVE_ONE_TIME_BINDINGS,
)

/** The kinds of the symbols of [buildAngular2IonicSymbols]. */
internal val IONIC_SYMBOL_KINDS: List<PolySymbolKind> = listOf(NG_COMPONENT_LIFECYCLE_HOOKS)

/**
 * Builds the static Angular symbols other than the blocks for the `@angular/core` [version].
 * An `if` with the [version] adds a symbol or a property that only some Angular versions have.
 * A new version that changes the symbols must also be an entry of [Angular2StaticSymbolsVersion].
 */
internal fun buildAngular2StaticSymbols(version: Angular2StaticSymbolsVersion): List<StaticWebSymbol> = staticWebSymbols {
  library(ANGULAR) {
    HTML_ELEMENTS {
      symbol(ELEMENT_NG_CONTAINER) {
        description("angular.element.ng-container")
        docUrl("https://angular.io/api/core/ng-container")
      }
      symbol(ELEMENT_NG_CONTENT) {
        description("angular.element.ng-content")
        docUrl("https://angular.io/api/core/ng-content")
        exclusiveFor(HTML_ATTRIBUTES)
        HTML_ATTRIBUTES {
          symbol(ATTR_SELECT) {
            description("angular.element.ng-content.attribute.select")
          }
        }
      }
      symbol(ELEMENT_NG_TEMPLATE) {
        description("angular.element.ng-template")
        docUrl("https://angular.io/api/core/ng-template")
      }
      symbol("Template tag extensions") {
        extension()
        pattern {
          group {
            oneOf {
              branch { literal("template") }
              branch { literal(ELEMENT_NG_TEMPLATE) }
            }
          }
        }
        HTML_ATTRIBUTES {
          symbol("Template binding") {
            virtual()
            pattern {
              group {
                literal("let-")
                completionPopup()
                regex(".*")
              }
            }
          }
        }
      }
      symbol("Angular directive element selector") {
        bindingPattern()
        pattern {
          group {
            items(NG_DIRECTIVE_ELEMENT_SELECTORS)
            symbolReference("Angular directive element selector")
          }
        }
      }
    }

    HTML_ATTRIBUTES {
      symbol("i18n") {
        description("angular.attribute.i18n")
        docUrl(I18N_DOC_URL)
        priority(Priority.HIGH)
        attributeValue(required = false)
        noHostBinding()
      }
      symbol(ATTR_NG_NON_BINDABLE) {
        description("angular.attribute.ngNonBindable")
        docUrl("https://angular.io/guide/attribute-directives#deactivating-angular-processing-with-ngnonbindable")
        priority(Priority.HIGH)
        attributeValue(kind = Kind.NO_VALUE)
        noHostBinding()
      }
      symbol("ngProjectAs") {
        description("angular.attribute.ngProjectAs")
        docUrl("https://angular.io/guide/content-projection#projecting-content-in-more-complex-environments")
        priority(Priority.HIGH)
        attributeValue(required = true, type = Type.STRING, langType = "string")
        noHostBinding()
      }
      symbol("Angular directive attribute selector") {
        bindingPattern()
        attributeValue(required = false)
        pattern {
          group {
            items(NG_DIRECTIVE_ATTRIBUTE_SELECTORS)
            symbolReference("Angular directive attribute selector")
          }
        }
      }
      symbol("Event binding") {
        virtual()
        attributeValue(kind = Kind.EXPRESSION, type = Type.COMPLEX, langType = "void")
        bindingPattern()
        pattern {
          group {
            items(NG_EVENT_BINDINGS)
            oneOf {
              branch { literal("("); symbolReference("event"); literal(")") }
              branch { lowestPrefix("on-"); completionPopup(); symbolReference("event") }
              branch { lowestPrefix("data-"); completionPopup(); literal("on-"); completionPopup(); symbolReference("event") }
              branch { lowestPrefix("data-"); completionPopup(); literal("("); symbolReference("event"); literal(")") }
            }
          }
        }
      }
      symbol("Property binding") {
        virtual()
        bindingPattern()
        pattern {
          group {
            items(NG_PROPERTY_BINDINGS)
            oneOf {
              branch { literal("["); symbolReference(); literal("]") }
              branch { lowestPrefix("bind-"); completionPopup(); symbolReference() }
              branch { lowestPrefix("data-"); completionPopup(); literal("bind-"); completionPopup(); symbolReference() }
              branch { lowestPrefix("data-"); completionPopup(); literal("["); symbolReference(); literal("]") }
            }
          }
        }
      }
      symbol("Banana box binding") {
        virtual()
        attributeValue(required = true, type = Type.OF_MATCH, kind = Kind.EXPRESSION)
        bindingPattern()
        pattern {
          group {
            items(NG_DIRECTIVE_IN_OUTS)
            oneOf {
              branch { literal("[("); symbolReference(); literal(")]") }
              branch { lowestPrefix("bindon-"); completionPopup(); symbolReference() }
              branch { lowestPrefix("data-"); completionPopup(); literal("bindon-"); completionPopup(); symbolReference() }
              branch { lowestPrefix("data-"); completionPopup(); literal("[("); symbolReference(); literal(")]") }
            }
          }
        }
        NG_DIRECTIVE_IN_OUTS {
          symbol("Unknown input/output") {
            priority(Priority.LOWEST)
            regexPattern(".+")
            docHidePattern()
            errorSymbol()
          }
        }
      }
      symbol("Template binding") {
        virtual()
        attributeValue(required = true, kind = Kind.EXPRESSION)
        bindingPattern()
        noHostBinding()
        pattern {
          group {
            items(NG_STRUCTURAL_DIRECTIVES)
            oneOf {
              branch { literal("*"); symbolReference("Structural Directive") }
              branch { lowestPrefix("data-"); completionPopup(); literal("*"); symbolReference("Structural Directive") }
            }
          }
        }
        NG_STRUCTURAL_DIRECTIVES {
          symbol("Unknown structural directive") {
            attributeValue(required = false)
            priority(Priority.LOWEST)
            regexPattern(".+")
            docHidePattern()
            errorSymbol()
          }
        }
      }
      symbol("One-time binding") {
        virtual()
        bindingPattern()
        pattern {
          group {
            items(NG_DIRECTIVE_ONE_TIME_BINDINGS)
            symbolReference("One-time binding")
          }
        }
        attributeValue(kind = Kind.PLAIN, type = Type.OF_MATCH)
      }
      symbol("Attribute bindings") {
        pattern {
          group {
            items(NG_DIRECTIVE_ATTRIBUTES)
            symbolReference("Attribute bindings")
          }
        }
        attributeValue(kind = Kind.PLAIN, type = Type.OF_MATCH)
      }
      symbol("Reference variable declaration") {
        virtual()
        noHostBinding()
        pattern {
          group {
            items(NG_REFERENCE_DECLARATIONS)
            priority(Priority.LOWEST)
            oneOf {
              branch { literal("#"); completionPopup(); symbolReference() }
              branch { literal("ref-"); completionPopup(); symbolReference() }
            }
          }
        }
        NG_REFERENCE_DECLARATIONS {
          symbol("Reference variable") {
            regexPattern(".*")
            docHidePattern()
            ignoreReferences()
            hideFromCompletion()
          }
        }
        attributeValue(required = false, kind = Kind.PLAIN, type = Type.SYMBOL)
        HTML_ATTRIBUTE_VALUES {
          symbol(NO_NAME) {
            pattern {
              group {
                items(NG_DIRECTIVE_EXPORTS_AS)
                symbolReference()
              }
            }
          }
        }
        NG_DIRECTIVE_EXPORTS_AS {
          symbol("Unknown directive exportAs identifier") {
            priority(Priority.LOWEST)
            regexPattern(".+")
            docHidePattern()
            errorSymbol()
          }
        }
      }
      symbol("Animation trigger assignment") {
        virtual()
        animationTriggerPattern()
        attributeValue(required = false)
        hideFromCompletion()
      }
      symbol("i18n attribute translation") {
        description("angular.attribute.i18n-translation")
        docUrl(I18N_DOC_URL)
        virtual()
        bindingPattern()
        noHostBinding()
        pattern {
          group {
            items(NG_I18N_ATTRIBUTES)
            literal("i18n-")
            completionPopup()
            symbolReference("name of the attribute to translate")
          }
        }
        attributeValue(kind = Kind.PLAIN, type = Type.STRING, required = false, langType = "string")
        NG_I18N_ATTRIBUTES {
          symbol("Absent attribute name") {
            priority(Priority.LOWEST)
            regexPattern(".+")
            docHidePattern()
            errorSymbol()
            hideFromCompletion()
          }
        }
      }
    }

    NG_PROPERTY_BINDINGS {
      symbol("Class binding") {
        attributeValue(required = true, type = Type.BOOLEAN, kind = Kind.EXPRESSION, langType = "boolean")
        bindingPattern()
        pattern {
          group {
            items(CSS_CLASSES)
            lowestPrefix("class.")
            completionPopup()
            symbolReference("CSS Class")
          }
        }
        CSS_CLASSES {
          symbol("Unknown CSS class") {
            priority(Priority.LOW)
            regexPattern(".+")
            docHidePattern()
            errorSymbol()
            hideFromCompletion()
          }
        }
      }
      symbol("Style binding") {
        attributeValue(required = true, type = Type.STRING, kind = Kind.EXPRESSION, langType = "string")
        bindingPattern()
        pattern {
          group {
            items(CSS_PROPERTIES)
            lowestPrefix("style.")
            completionPopup()
            symbolReference("CSS Property")
            optional {
              items(*CSS_UNITS)
              priority(Priority.LOWEST)
              literal(".")
              completionPopup()
              symbolReference("unit")
            }
          }
        }
      }
      symbol("Attribute binding") {
        attributeValue(required = true, type = Type.OF_MATCH, kind = Kind.EXPRESSION)
        bindingPattern()
        pattern {
          group {
            symbolsResolver(StaticWebSymbolsResolver.of(StaticWebSymbolsResolver.Reference(HTML_ATTRIBUTES, includeVirtual = false)))
            lowestPrefix("attr.")
            completionPopup()
            symbolReference("HTML Attribute")
          }
        }
        HTML_ATTRIBUTES {
          symbol("Namespaced attribute") {
            regexPattern(".+:.+")
            docHidePattern()
          }
          symbol("Custom data attribute") {
            regexPattern("data-.+")
            docHidePattern()
            hideFromCompletion()
          }
        }
      }
      symbol("Property binding") {
        attributeValue(required = true, type = Type.OF_MATCH, kind = Kind.EXPRESSION)
        pattern {
          group {
            oneOf {
              branch { propertyBindingGroup(JS_PROPERTIES, Priority.HIGH) }
              branch { propertyBindingGroup(NG_DIRECTIVE_INPUTS, Priority.HIGH) }
              branch { propertyBindingGroup(NG_CUSTOM_PROPERTY, Priority.NORMAL) }
              // The group has the priority of the `Unknown property` symbol.
              branch { propertyBindingGroup(NG_UNKNOWN_PROPERTY, Priority.LOW) }
            }
          }
        }
        NG_UNKNOWN_PROPERTY {
          symbol("Unknown property") {
            priority(Priority.LOW)
            regexPattern(".+")
            docHidePattern()
            errorSymbol()
            hideFromCompletion()
          }
        }
      }
      symbol("Animation trigger assignment") {
        attributeValue(required = false)
        animationTriggerPattern()
        hideFromCompletion()
      }
    }

    NG_EVENT_BINDINGS {
      symbol("Event Binding") {
        bindingPattern()
        pattern {
          group {
            oneOf {
              branch {
                group {
                  items(JS_EVENTS, NG_DIRECTIVE_OUTPUTS)
                  priority(Priority.HIGH)
                  symbolReference("event")
                }
              }
              branch {
                group {
                  items(NG_CUSTOM_EVENTS)
                  priority(Priority.NORMAL)
                  symbolReference("event")
                }
              }
            }
          }
        }
      }
    }

    NG_CUSTOM_EVENTS {
      symbol("Extended key events") {
        priority(Priority.NORMAL)
        pattern {
          group {
            group {
              oneOf {
                regexBranches("keyup", "keydown")
              }
            }
            optionalRepeating {
              symbolsResolver(StaticWebSymbolsResolver.of(
                StaticWebSymbolsResolver.Reference(NG_KEY_EVENT_MODIFIERS, nameConversionRules = listOf(KEY_EVENT_MODIFIER_NAME_RULES))))
              priority(Priority.HIGH)
              unique(true)
              literal(".")
              completionPopup()
              symbolReference("key event modifier")
            }
            group {
              items(NG_KEY_NAMES)
              literal(".")
              completionPopup()
              symbolReference("key name")
            }
          }
        }
        NG_KEY_EVENT_MODIFIERS {
          for (modifier in listOf("alt", "control", "meta", "shift")) {
            symbol(modifier)
          }
          symbol("code") {
            NG_KEY_NAMES {
              symbol("Custom key code") {
                regexPattern(".*")
                priority(Priority.LOWEST)
                docHidePattern()
                hideFromCompletion()
              }
              symbol("Key code") {
                priority(Priority.HIGH)
                pattern {
                  group {
                    oneOf {
                      regexBranches(*KEY_CODES)
                      branch {
                        group {
                          group {
                            oneOf {
                              regexBranches("digit", "numpad")
                            }
                          }
                          regex("[0-9]")
                        }
                      }
                      branch {
                        group {
                          regex("key")
                          regex("[A-Z]")
                        }
                      }
                      branch {
                        group {
                          regex("f")
                          regex("[0-9]|1[0-9]|2[0-4]")
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
        NG_KEY_NAMES {
          symbol("Extended event special key") {
            pattern {
              group {
                oneOf {
                  regexBranches(*SPECIAL_KEYS)
                }
              }
            }
          }
          symbol("Extended event standard key") {
            description("angular.key-name.standard")
            priority(Priority.LOW)
            regexPattern("f1[1-9]|f20|f[1-9]|[a-z]|[0-9]|[\\`~\\!@#\\$%\\^\\&\\*\\(\\)_+\\-\\[\\]\\{\\}\\|;:,\\?]")
            docHidePattern()
            hideFromCompletion()
          }
        }
      }
      symbol("Namespaced event") {
        regexPattern(".+:.+")
        docHidePattern()
        hideFromCompletion()
      }
      symbol("Animation callback") {
        regexPattern("@.+")
        docHidePattern()
      }
    }

    NG_TEMPLATE_BINDING_KEYWORDS {
      symbol("as")
      symbol("let")
    }

    NG_COMPONENT_LIFECYCLE_HOOKS {
      for ((name, url) in LIFECYCLE_HOOKS) {
        symbol(name) {
          description("angular.lifecycle-hook.$name")
          docUrl(url)
          if (name == "ngOnChanges") {
            JS_PARAMETERS {
              symbol("changes") {
                type("import('@angular/core').SimpleChanges<__CLASS_NAME__>")
              }
            }
          }
        }
      }
    }

    NG_IMPLICIT_FIELD_USAGES {
      symbol("effect") { importModule("@angular/core") }
      symbol("afterRenderEffect") { importModule("@angular/core") }
      symbol("createEffect") { importModule("@ngrx/effects") }
    }
  }

  library(ANGULAR_HACKS) {
    NG_DIRECTIVE_ONE_TIME_BINDINGS {
      symbol("mat-sort-header") {
        extension()
        attributeValue(required = false)
      }
    }
  }

  library(HAMMERJS) {
    JS_EVENTS {
      hammerJsEvent("pan", "start", "move", "end", "cancel", "left", "right", "up", "down")
      hammerJsEvent("pinch", "start", "move", "end", "cancel", "in", "out")
      symbol("press") {
        hammerJsEventProperties("press")
        pattern {
          group {
            oneOf {
              branch { literal("press") }
              branch { literal("pressup") }
            }
          }
        }
      }
      hammerJsEvent("rotate", "start", "move", "end", "cancel")
      hammerJsEvent("swipe", "left", "right", "up", "down")
      symbol("tap") {
        hammerJsEventProperties("tap")
      }
    }
  }

  library(ANGULAR_CORE) {
    HTML_ATTRIBUTES {
      if (version >= V_16_0) {
        symbol("ngCspNonce") {
          description("angular.attribute.ngCspNonce")
          docUrl("https://angular.dev/best-practices/security#content-security-policy")
          attributeValue(required = true, kind = Kind.PLAIN)
          noHostBinding()
        }
        symbol("ngSkipHydration") {
          description("angular.attribute.ngSkipHydration")
          docUrl("https://angular.dev/guide/hydration#how-to-skip-hydration-for-particular-components")
          attributeValue(kind = Kind.NO_VALUE)
          noHostBinding()
        }
      }
      if (version >= V_20_2) {
        animateAttribute("animate.enter", "angular.attribute.animate.enter", "https://angular.dev/guide/animations#animateenter")
        animateAttribute("animate.leave", "angular.attribute.animate.leave", "https://angular.dev/guide/animations#animateleave")
      }
    }

    NG_EVENT_BINDINGS {
      if (version >= V_20_2) {
        animateEventBinding("animate.enter")
        animateEventBinding("animate.leave")
      }
    }

    NG_CUSTOM_PROPERTY {
      if (version >= V_20_2) {
        symbol("animate.enter") {
          description("angular.custom-property.animate.enter")
          docUrl("https://angular.dev/guide/animations#animateenter")
          type("string|string[]")
        }
        symbol("animate.leave") {
          description("angular.custom-property.animate.leave")
          docUrl("https://angular.dev/guide/animations#animateleave")
          type("string|string[]")
        }
      }
    }

    CSS_PSEUDO_ELEMENTS {
      symbol("ng-deep") {
        when {
          version >= V_19_0 -> {
            description("angular.pseudo-element.ng-deep")
            docUrl("https://v19.angular.dev/guide/components/styling#ng-deep")
          }
          version >= V_18_0 -> {
            description("angular.pseudo-element.ng-deep")
            docUrl("https://v18.angular.dev/guide/components/styling#ng-deep")
          }
          else -> {
            description("angular.pseudo-element.ng-deep.legacy")
            docUrl("https://angular.io/guide/component-styles#deprecated-deep--and-ng-deep")
            if (version >= V_10_0) deprecated()
          }
        }
        textAttributesKey("NG.DEEP_PSEUDO")
      }
    }
  }
}

/**
 * Builds the static symbols of the Ionic library for Angular.
 */
internal fun buildAngular2IonicSymbols(): List<StaticWebSymbol> = staticWebSymbols {
  library(IONIC_ANGULAR) {
    NG_COMPONENT_LIFECYCLE_HOOKS {
      for (name in listOf("ionViewWillEnter", "ionViewDidEnter", "ionViewWillLeave", "ionViewDidLeave")) {
        symbol(name) {
          description("angular.ionic.lifecycle-hook.$name")
          docUrl("https://ionicframework.com/docs/angular/lifecycle#ionic-page-events")
        }
      }
    }
  }
}

private fun StaticWebSymbolKindBuilder.animateAttribute(name: String, descriptionKey: String, url: String) {
  symbol(name) {
    description(descriptionKey)
    docUrl(url)
    attributeValue(required = true, kind = Kind.PLAIN, type = Type.SYMBOL)
    HTML_ATTRIBUTE_VALUES {
      symbol("CSS classes") {
        pattern {
          group {
            items(CSS_CLASS_LIST)
            symbolReference("CSS classes")
          }
        }
      }
    }
  }
}

private fun StaticWebSymbolKindBuilder.animateEventBinding(name: String) {
  symbol(name) {
    description("angular.event-binding.animate")
    docUrl("https://angular.dev/guide/animations#event-bindings-functions-and-third-party-libraries")
    type("AnimationCallbackEvent", "@angular/core")
  }
}

/** Adds a Hammer.js event, which also matches the name with each of the [suffixes] or without a suffix. */
private fun StaticWebSymbolKindBuilder.hammerJsEvent(name: String, vararg suffixes: String) {
  symbol(name) {
    hammerJsEventProperties(name)
    pattern {
      group {
        literal(name)
        group {
          oneOf {
            branch { literal("") }
            for (suffix in suffixes) {
              branch { literal(suffix) }
            }
          }
        }
      }
    }
  }
}

private fun StaticWebSymbolBuilder.hammerJsEventProperties(name: String) {
  description("angular.hammerjs.event.$name")
  docUrl("https://hammerjs.github.io/recognizer-$name/")
  type("HammerInput", "hammerjs")
}

private fun StaticWebSymbolBuilder.animationTriggerPattern() {
  pattern {
    group {
      literal("@")
      regex(".+")
    }
  }
}

/** Adds the [prefix] with the lowest priority, so that a name without the prefix wins. */
private fun PolySymbolPatternBuilder.lowestPrefix(prefix: String) {
  group {
    priority(Priority.LOWEST)
    literal(prefix)
  }
}

private fun PolySymbolPatternBuilder.propertyBindingGroup(kind: PolySymbolKind, groupPriority: Priority) {
  group {
    items(kind)
    priority(groupPriority)
    symbolReference("Property binding")
  }
}

/** Adds a branch with a case-insensitive regular expression for each of the [regexes]. */
private fun AlternativesBuilder.regexBranches(vararg regexes: String) {
  for (regex in regexes) {
    branch { regex(regex) }
  }
}

private const val I18N_DOC_URL = "https://angular.io/guide/i18n-common-prepare"

/** The name of a symbol that a web-types file did not name. */
private const val NO_NAME = "<no-name>"

/** The names and the documentation URLs of the Angular lifecycle hooks. */
private val LIFECYCLE_HOOKS: List<Pair<String, String>> = listOf(
  "ngOnInit" to "https://angular.dev/guide/components/lifecycle#ngoninit",
  "ngOnChanges" to "https://angular.dev/guide/components/lifecycle#ngonchanges",
  "ngDoCheck" to "https://angular.dev/guide/components/lifecycle#ngdocheck",
  "ngAfterContentInit" to "https://angular.dev/guide/components/lifecycle#ngaftercontentinit",
  "ngAfterContentChecked" to "https://angular.dev/guide/components/lifecycle#ngaftercontentchecked",
  "ngAfterViewInit" to "https://angular.dev/guide/components/lifecycle#ngafterviewinit",
  "ngAfterViewChecked" to "angular.dev/guide/components/lifecycle#ngafterviewchecked",
  "ngOnDestroy" to "https://angular.dev/guide/components/lifecycle#ngondestroy",
)

/** The key event modifiers match in lower case, and the code completion shows them as they are. */
private val KEY_EVENT_MODIFIER_NAME_RULES: PolySymbolNameConversionRules =
  PolySymbolNameConversionRules.builder()
    .addCanonicalNamesRule(NG_KEY_EVENT_MODIFIERS, PolySymbolNameConverter { listOf(it.lowercase(Locale.US)) })
    .addMatchNamesRule(NG_KEY_EVENT_MODIFIERS, PolySymbolNameConverter { listOf(it.lowercase(Locale.US)) })
    .addCompletionVariantsRule(NG_KEY_EVENT_MODIFIERS, PolySymbolNameConverter { listOf(it) })
    .build()

private val SPECIAL_KEYS: Array<String> = arrayOf(
  "space", "dot", "esc", "escape", "enter", "tab", "arrowDown", "arrowLeft", "arrowRight", "arrowUp", "end", "home", "pageDown",
  "pageUp", "backspace", "delete", "insert", "contextMenu", "help", "printScreen", "os",
)

private val KEY_CODES: Array<String> = arrayOf(
  "space", "dot", "escape", "enter", "tab", "arrowDown", "arrowLeft", "arrowRight", "arrowUp", "end", "home", "pageDown", "pageUp",
  "backspace", "delete", "insert", "contextMenu", "help", "printScreen", "altRight", "backquote", "backslash", "bracketLeft",
  "bracketRight", "capsLock", "comma", "controlLeft", "controlRight", "equal", "intlBackslash", "intlRo", "intlYen", "lang1", "lang2",
  "mediaTrackNext", "mediaTrackPrevious", "metaLeft", "metaRight", "minus", "numLock", "numpadAdd", "numpadComma", "numpadDecimal",
  "numpadDivide", "numpadMultiply", "numpadSubtract", "osLeft", "period", "quote", "scrollLock", "semicolon", "shiftLeft",
  "shiftRight", "slash", "unidentified", "volumeDown", "volumeMute", "volumeUp", "wakeUp",
)
