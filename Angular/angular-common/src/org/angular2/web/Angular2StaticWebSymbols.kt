// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.model.Pointer
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbol.DocHidePatternProperty
import com.intellij.polySymbols.PolySymbol.HideFromCompletionProperty
import com.intellij.polySymbols.PolySymbol.TextAttributesKeyProperty
import com.intellij.polySymbols.PolySymbolApiStatus
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.PolySymbolModifier
import com.intellij.polySymbols.PolySymbolProperty
import com.intellij.polySymbols.css.CSS_PSEUDO_ELEMENTS
import com.intellij.polySymbols.css.CssArgumentProperty
import com.intellij.polySymbols.html.HtmlAttributeValueProperty
import com.intellij.polySymbols.html.PolySymbolHtmlAttributeValue
import com.intellij.polySymbols.patterns.GroupPatternBuilder
import com.intellij.polySymbols.patterns.PolySymbolPattern
import com.intellij.polySymbols.patterns.PolySymbolPatternBuilder
import com.intellij.polySymbols.patterns.polySymbolPattern
import com.intellij.polySymbols.query.PolySymbolListSymbolsQueryParams
import com.intellij.polySymbols.query.PolySymbolQueryStack
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.polySymbols.query.PolySymbolWithPattern
import com.intellij.polySymbols.utils.PolySymbolTypeSupport
import com.intellij.polySymbols.utils.PolySymbolTypeSupport.TypeSupportProperty
import org.jetbrains.annotations.PropertyKey

/**
 * A static Angular symbol other than a block, such as `ngNonBindable`, `::ng-deep` or the `(event)` binding pattern.
 *
 * The symbol is also a scope of the symbols that it holds, such as the `select` attribute of `ng-content`.
 * It keeps its JS type as a [PolySymbolTypeSupport.TypeReference],
 * and the type support of [Angular2StaticSymbolTypeSupport] resolves it, if the type support is available.
 * [Angular2StaticSymbolBuilder] builds the symbol.
 */
internal open class Angular2StaticWebSymbol(
  final override val kind: PolySymbolKind,
  final override val name: String,
  final override val library: Angular2StaticSymbolLibrary,
  descriptionKey: String?,
  docUrl: String?,
  final override val priority: PolySymbol.Priority?,
  private val flags: Int,
  private val attributeValue: PolySymbolHtmlAttributeValue?,
  private val type: PolySymbolTypeSupport.TypeReference?,
  private val textAttributesKey: String?,
  private val importModule: String?,
  private val nestedSymbols: Map<PolySymbolKind, List<PolySymbol>>,
  private val exclusiveFor: PolySymbolKind?,
) : Angular2StaticSymbol(descriptionKey, docUrl), PolySymbolScope {

  final override val modifiers: Set<PolySymbolModifier>
    get() = if (flags and VIRTUAL != 0) VIRTUAL_MODIFIERS else emptySet()

  final override val apiStatus: PolySymbolApiStatus
    get() = if (flags and DEPRECATED != 0) PolySymbolApiStatus.Deprecated else PolySymbolApiStatus.Stable

  final override val extension: Boolean
    get() = flags and EXTENSION != 0

  override fun <T : Any> get(property: PolySymbolProperty<T>): T? {
    val value: Any? = when (property) {
      TypeSupportProperty -> Angular2StaticSymbolTypeSupport.getInstance().typeSupport
      HtmlAttributeValueProperty -> attributeValue
      HideFromCompletionProperty -> flag(HIDE_FROM_COMPLETION)
      DocHidePatternProperty -> flag(DOC_HIDE_PATTERN)
      Angular2BindingPatternProperty -> flag(BINDING_PATTERN)
      Angular2ErrorSymbolProperty -> flag(ERROR_SYMBOL)
      Angular2HostBindingProperty -> if (flags and NO_HOST_BINDING != 0) false else null
      TextAttributesKeyProperty -> textAttributesKey?.let { TextAttributesKey.find(it) }
      CssArgumentProperty -> if (kind == CSS_PSEUDO_ELEMENTS) false else null
      IGNORE_REFERENCES_PROPERTY -> flag(IGNORE_REFERENCES)
      IMPORT_PROPERTY -> importModule
      else -> {
        val type = type
        val typeSupport = if (type != null) Angular2StaticSymbolTypeSupport.getInstance().typeSupport else null
        if (typeSupport != null && property == typeSupport.typeProperty)
          typeSupport.resolve(listOf(type!!))
        else
          return super.get(property)
      }
    }
    return property.tryCast(value)
  }

  private fun flag(mask: Int): Boolean? =
    if (flags and mask != 0) true else null

  final override fun getSymbols(kind: PolySymbolKind, params: PolySymbolListSymbolsQueryParams, stack: PolySymbolQueryStack): List<PolySymbol> {
    val symbols = nestedSymbols[kind] ?: return emptyList()
    return if (symbols.all { params.accept(it) }) symbols else symbols.filter { params.accept(it) }
  }

  final override fun isExclusiveFor(kind: PolySymbolKind): Boolean =
    kind == exclusiveFor

  override fun createPointer(): Pointer<out Angular2StaticWebSymbol> =
    Pointer.hardPointer(this)

  companion object {
    internal const val VIRTUAL: Int = 1
    internal const val EXTENSION: Int = 1 shl 1
    internal const val DEPRECATED: Int = 1 shl 2
    internal const val HIDE_FROM_COMPLETION: Int = 1 shl 3
    internal const val DOC_HIDE_PATTERN: Int = 1 shl 4
    internal const val BINDING_PATTERN: Int = 1 shl 5
    internal const val ERROR_SYMBOL: Int = 1 shl 6
    internal const val NO_HOST_BINDING: Int = 1 shl 7
    internal const val IGNORE_REFERENCES: Int = 1 shl 8

    private val VIRTUAL_MODIFIERS: Set<PolySymbolModifier> = setOf(PolySymbolModifier.VIRTUAL)

    /** Tells the reference provider of the platform to skip the PSI references to the symbol. */
    private val IGNORE_REFERENCES_PROPERTY: PolySymbolProperty<Boolean> = PolySymbolProperty["ij-no-psi-refs"]

    /** The module that must declare the function of an implicit field usage. The JS support of the platform reads it. */
    private val IMPORT_PROPERTY: PolySymbolProperty<String> = PolySymbolProperty["import"]
  }
}

/**
 * A static Angular symbol with a [pattern], which matches a set of names.
 */
internal class Angular2StaticWebSymbolWithPattern(
  kind: PolySymbolKind,
  name: String,
  library: Angular2StaticSymbolLibrary,
  descriptionKey: String?,
  docUrl: String?,
  priority: PolySymbol.Priority?,
  flags: Int,
  attributeValue: PolySymbolHtmlAttributeValue?,
  type: PolySymbolTypeSupport.TypeReference?,
  textAttributesKey: String?,
  importModule: String?,
  nestedSymbols: Map<PolySymbolKind, List<PolySymbol>>,
  exclusiveFor: PolySymbolKind?,
  override val pattern: PolySymbolPattern,
) : Angular2StaticWebSymbol(kind, name, library, descriptionKey, docUrl, priority, flags, attributeValue, type, textAttributesKey,
                            importModule, nestedSymbols, exclusiveFor), PolySymbolWithPattern {

  override fun createPointer(): Pointer<Angular2StaticWebSymbolWithPattern> =
    Pointer.hardPointer(this)
}

/**
 * The HTML attribute value of a static Angular symbol.
 * The type support of [Angular2StaticSymbolTypeSupport] resolves the [langType] from the [langTypeName], if the type support is available.
 */
private class Angular2StaticAttributeValue(
  override val kind: PolySymbolHtmlAttributeValue.Kind?,
  override val type: PolySymbolHtmlAttributeValue.Type?,
  override val required: Boolean?,
  private val langTypeName: String?,
) : PolySymbolHtmlAttributeValue {

  override val langType: Any?
    get() = langTypeName?.let { name ->
      Angular2StaticSymbolTypeSupport.getInstance().typeSupport?.resolve(listOf(PolySymbolTypeSupport.TypeReference.create(null, name)))
    }
}

/**
 * Builds the static Angular symbols in the layout of a web-types file.
 * The [body] adds the symbols of each library, and it groups them by kind:
 *
 * ```
 * angular2StaticSymbols {
 *   library(ANGULAR) {
 *     HTML_ATTRIBUTES {
 *       symbol("ngNonBindable") {
 *         description("angular.attribute.ngNonBindable")
 *       }
 *     }
 *   }
 * }
 * ```
 */
internal fun angular2StaticSymbols(body: Angular2StaticSymbolsBuilder.() -> Unit): List<Angular2StaticWebSymbol> =
  Angular2StaticSymbolsBuilder().apply(body).build()

@DslMarker
internal annotation class Angular2StaticSymbolDsl

/** Builds the static Angular symbols of each library. */
@Angular2StaticSymbolDsl
internal class Angular2StaticSymbolsBuilder {
  private val symbols: MutableList<Angular2StaticWebSymbol> = ArrayList()

  /** Adds the symbols of the [library]. */
  fun library(library: Angular2StaticSymbolLibrary, body: Angular2StaticSymbolHolderBuilder.() -> Unit) {
    Angular2StaticLibraryBuilder(library, symbols).body()
  }

  internal fun build(): List<Angular2StaticWebSymbol> =
    symbols.toList()
}

/**
 * Builds a library or a symbol, which holds symbols of a [library].
 */
@Angular2StaticSymbolDsl
internal sealed class Angular2StaticSymbolHolderBuilder(internal val library: Angular2StaticSymbolLibrary) {

  /** Adds the symbols of this kind, as a section of a web-types file, such as `"attributes": [...]`, does. */
  operator fun PolySymbolKind.invoke(body: Angular2StaticSymbolKindBuilder.() -> Unit) {
    Angular2StaticSymbolKindBuilder(this, this@Angular2StaticSymbolHolderBuilder).body()
  }

  internal abstract fun add(symbol: Angular2StaticWebSymbol)
}

private class Angular2StaticLibraryBuilder(
  library: Angular2StaticSymbolLibrary,
  private val symbols: MutableList<Angular2StaticWebSymbol>,
) : Angular2StaticSymbolHolderBuilder(library) {

  override fun add(symbol: Angular2StaticWebSymbol) {
    symbols.add(symbol)
  }
}

/** Builds the symbols of one kind. */
@Angular2StaticSymbolDsl
internal class Angular2StaticSymbolKindBuilder(
  private val kind: PolySymbolKind,
  private val holder: Angular2StaticSymbolHolderBuilder,
) {
  /** Adds a symbol with the [name]. */
  fun symbol(name: String, body: Angular2StaticSymbolBuilder.() -> Unit = {}) {
    holder.add(Angular2StaticSymbolBuilder(kind, name, holder.library).apply(body).build())
  }
}

/**
 * Builds a static Angular symbol of the [library], and the symbols that it holds.
 */
internal class Angular2StaticSymbolBuilder(
  private val kind: PolySymbolKind,
  private val name: String,
  library: Angular2StaticSymbolLibrary,
) : Angular2StaticSymbolHolderBuilder(library) {
  private var descriptionKey: String? = null
  private var docUrl: String? = null
  private var priority: PolySymbol.Priority? = null
  private var flags: Int = 0
  private var attributeValue: PolySymbolHtmlAttributeValue? = null
  private var type: PolySymbolTypeSupport.TypeReference? = null
  private var textAttributesKey: String? = null
  private var importModule: String? = null
  private var exclusiveFor: PolySymbolKind? = null
  private var pattern: PolySymbolPattern? = null
  private val nestedSymbols: MutableMap<PolySymbolKind, MutableList<PolySymbol>> = LinkedHashMap()

  fun description(@PropertyKey(resourceBundle = Angular2SymbolsDocBundle.BUNDLE) key: String) {
    descriptionKey = key
  }

  fun docUrl(url: String) {
    docUrl = url
  }

  fun priority(value: PolySymbol.Priority) {
    priority = value
  }

  fun virtual() {
    flags = flags or Angular2StaticWebSymbol.VIRTUAL
  }

  fun extension() {
    flags = flags or Angular2StaticWebSymbol.EXTENSION
  }

  fun deprecated() {
    flags = flags or Angular2StaticWebSymbol.DEPRECATED
  }

  fun hideFromCompletion() {
    flags = flags or Angular2StaticWebSymbol.HIDE_FROM_COMPLETION
  }

  fun docHidePattern() {
    flags = flags or Angular2StaticWebSymbol.DOC_HIDE_PATTERN
  }

  /** Sets [Angular2BindingPatternProperty]. */
  fun bindingPattern() {
    flags = flags or Angular2StaticWebSymbol.BINDING_PATTERN
  }

  /** Sets [Angular2ErrorSymbolProperty]. */
  fun errorSymbol() {
    flags = flags or Angular2StaticWebSymbol.ERROR_SYMBOL
  }

  /** Sets [Angular2HostBindingProperty] to `false`. */
  fun noHostBinding() {
    flags = flags or Angular2StaticWebSymbol.NO_HOST_BINDING
  }

  /** Tells the reference provider of the platform to skip the PSI references to the symbol. */
  fun ignoreReferences() {
    flags = flags or Angular2StaticWebSymbol.IGNORE_REFERENCES
  }

  /**
   * Sets the HTML attribute value. The [langType] is the name of a JS type, such as `string`.
   */
  fun attributeValue(
    kind: PolySymbolHtmlAttributeValue.Kind? = null,
    type: PolySymbolHtmlAttributeValue.Type? = null,
    required: Boolean? = null,
    langType: String? = null,
  ) {
    attributeValue = Angular2StaticAttributeValue(kind, type, required, langType)
  }

  /** Sets the JS type of the symbol. The [module] declares the type [name], or the type is global, if the module is `null`. */
  fun type(name: String, module: String? = null) {
    type = PolySymbolTypeSupport.TypeReference.create(module, name)
  }

  fun textAttributesKey(key: String) {
    textAttributesKey = key
  }

  /** Sets the module that must declare the function of an implicit field usage. */
  fun importModule(module: String) {
    importModule = module
  }

  fun exclusiveFor(kind: PolySymbolKind) {
    exclusiveFor = kind
  }

  fun pattern(body: PolySymbolPatternBuilder.() -> Unit) {
    pattern = polySymbolPattern(body)
  }

  /** Sets a case-insensitive regular expression pattern. */
  fun regexPattern(regex: String) {
    pattern = polySymbolPattern { regex(regex) }
  }

  override fun add(symbol: Angular2StaticWebSymbol) {
    nestedSymbols.getOrPut(symbol.kind) { ArrayList(2) }.add(symbol)
  }

  internal fun build(): Angular2StaticWebSymbol {
    val nested = when (nestedSymbols.size) {
      0 -> emptyMap()
      1 -> nestedSymbols.entries.first().let { (kind, symbols) -> mapOf(kind to symbols.toList()) }
      else -> nestedSymbols.mapValues { it.value.toList() }
    }
    val pattern = pattern
    return if (pattern != null)
      Angular2StaticWebSymbolWithPattern(kind, name, library, descriptionKey, docUrl, priority, flags, attributeValue, type,
                                         textAttributesKey, importModule, nested, exclusiveFor, pattern)
    else
      Angular2StaticWebSymbol(kind, name, library, descriptionKey, docUrl, priority, flags, attributeValue, type,
                              textAttributesKey, importModule, nested, exclusiveFor)
  }
}

/** Resolves the symbols of the [kinds] in this group, as the `items` of a web-types pattern do. */
internal fun GroupPatternBuilder.items(vararg kinds: PolySymbolKind) {
  symbolsResolver(Angular2StaticSymbolsResolver.of(*kinds))
}
