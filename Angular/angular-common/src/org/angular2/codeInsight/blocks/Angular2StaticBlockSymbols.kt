// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.blocks

import com.intellij.model.Pointer
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.PolySymbolModifier
import com.intellij.polySymbols.PolySymbolProperty
import com.intellij.polySymbols.js.JS_KEYWORDS
import com.intellij.polySymbols.js.JS_SYMBOLS
import com.intellij.polySymbols.js.JsSymbolKindProperty
import com.intellij.polySymbols.js.JsSymbolSymbolKind
import com.intellij.polySymbols.patterns.PolySymbolPattern
import com.intellij.polySymbols.patterns.polySymbolPattern
import com.intellij.polySymbols.query.PolySymbolListSymbolsQueryParams
import com.intellij.polySymbols.query.PolySymbolQueryStack
import com.intellij.polySymbols.query.PolySymbolWithPattern
import com.intellij.polySymbols.utils.PolySymbolTypeSupport
import com.intellij.polySymbols.utils.PolySymbolTypeSupport.TypeSupportProperty
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolBase
import org.angular2.web.Angular2StaticSymbolLibrary.ANGULAR_CORE
import org.angular2.web.Angular2SymbolsDocBundle
import org.angular2.web.Angular2StaticSymbolTypeSupport
import org.angular2.web.NG_BLOCKS
import org.angular2.web.NG_BLOCK_PARAMETERS
import org.angular2.web.NG_BLOCK_PARAMETER_PREFIXES
import org.angular2.web.NG_DEFER_ON_TRIGGERS
import org.jetbrains.annotations.PropertyKey

/**
 * Builds the static Angular blocks in the layout of a web-types file.
 * Each list of the result, such as the parameters of a block, is sorted by name.
 *
 * ```
 * angular2StaticBlocks {
 *   block("if") {
 *     description("angular.block.if")
 *     primary()
 *     primaryExpression()
 *   }
 * }
 * ```
 */
internal fun angular2StaticBlocks(body: Angular2StaticBlocksBuilder.() -> Unit): List<Angular2HtmlBlockSymbol> =
  Angular2StaticBlocksBuilder().apply(body).build()

@DslMarker
internal annotation class Angular2StaticBlockDsl

@Angular2StaticBlockDsl
internal class Angular2StaticBlocksBuilder {
  private val blocks: MutableList<Angular2HtmlBlockSymbol> = ArrayList()

  /** Adds a block, such as `@if`, with the [name] without the `@` character. */
  fun block(name: String, body: Angular2StaticBlockBuilder.() -> Unit) {
    blocks.add(Angular2StaticBlockBuilder(name).apply(body).build())
  }

  internal fun build(): List<Angular2HtmlBlockSymbol> =
    blocks.sortedBy { it.name }
}

/** Builds a static Angular symbol that has a description and a documentation URL. */
@Angular2StaticBlockDsl
internal sealed class Angular2StaticBlockSymbolBuilder(protected val name: String) {
  protected var descriptionKey: String? = null
  protected var docUrl: String? = null

  fun description(@PropertyKey(resourceBundle = Angular2SymbolsDocBundle.BUNDLE) key: String) {
    descriptionKey = key
  }

  fun docUrl(url: String) {
    docUrl = url
  }
}

/** Builds a block or a parameter prefix. Both hold parameters. */
internal sealed class Angular2StaticBlockParametersBuilder(name: String) : Angular2StaticBlockSymbolBuilder(name) {
  protected val parameters: MutableList<Angular2BlockParameterSymbol> = ArrayList()

  /** Adds a parameter, such as `track` of `@for`. */
  fun parameter(name: String, body: Angular2StaticBlockParameterBuilder.() -> Unit = {}) {
    parameters.add(Angular2StaticBlockParameterBuilder(name).apply(body).build())
  }

  /** Adds the primary expression parameter, such as the condition of `@if`. */
  fun primaryExpression(required: Boolean = true) {
    parameter(Angular2BlockParameterSymbol.PRIMARY_EXPRESSION) {
      if (required) required() else optional()
    }
  }
}

internal class Angular2StaticBlockBuilder(name: String) : Angular2StaticBlockParametersBuilder(name) {
  private var isPrimary: Boolean = false
  private var primaryBlock: String? = null
  private var isUnique: Boolean = false
  private var order: String? = null
  private var hasNestedSecondaryBlocks: Boolean = false
  private var isExclusiveForJs: Boolean = false
  private val parameterPrefixes: MutableList<Angular2BlockParameterPrefixSymbol> = ArrayList()
  private val implicitVariables: MutableList<PolySymbol> = ArrayList()

  /** Makes the block a primary block, such as `@if`, which starts a group of blocks. */
  fun primary() {
    isPrimary = true
  }

  /** Makes the block a secondary block of the [name] block, as `@else` is for `@if`. */
  fun primaryBlock(name: String) {
    primaryBlock = name
  }

  /** Allows the block only once in its group of blocks. */
  fun unique() {
    isUnique = true
  }

  /** Requires the block to be the last one in its group of blocks. */
  fun last() {
    order = "last"
  }

  /** Recommends the block to be the last one in its group of blocks. */
  fun preferredLast() {
    order = "preferred-last"
  }

  /** Makes the secondary blocks nested in the primary block, as `@case` is in `@switch`. */
  fun nestedSecondaryBlocks() {
    hasNestedSecondaryBlocks = true
  }

  /** Hides the other JS symbols and keywords in the block. */
  fun exclusiveForJs() {
    isExclusiveForJs = true
  }

  /** Adds a parameter prefix, such as `prefetch` of `@defer`. */
  fun parameterPrefix(name: String, body: Angular2StaticBlockParameterPrefixBuilder.() -> Unit = {}) {
    parameterPrefixes.add(Angular2StaticBlockParameterPrefixBuilder(name).apply(body).build())
  }

  /** Adds an implicit variable, such as `$index` of `@for`. The [type] is a JS type in the TypeScript syntax. */
  fun implicitVariable(name: String, type: String, body: Angular2StaticBlockImplicitVariableBuilder.() -> Unit = {}) {
    implicitVariables.add(Angular2StaticBlockImplicitVariableBuilder(name, type).apply(body).build())
  }

  internal fun build(): Angular2HtmlBlockSymbol =
    Angular2StaticBlockSymbol(
      name, descriptionKey, docUrl, isPrimary, primaryBlock, isUnique, order, hasNestedSecondaryBlocks, isExclusiveForJs,
      parameters.sortedBy { it.name }, parameterPrefixes.sortedBy { it.name }, implicitVariables.sortedBy { it.name },
    )
}

internal class Angular2StaticBlockParameterPrefixBuilder(name: String) : Angular2StaticBlockParametersBuilder(name) {
  internal fun build(): Angular2BlockParameterPrefixSymbol =
    Angular2StaticBlockParameterPrefixSymbol(name, descriptionKey, docUrl, parameters.sortedBy { it.name })
}

internal class Angular2StaticBlockParameterBuilder(name: String) : Angular2StaticBlockSymbolBuilder(name) {
  private var required: Boolean? = null
  private var priority: PolySymbol.Priority? = null
  private var isUnique: Boolean = false
  private var hasContent: Boolean = true
  private var isExclusiveForJs: Boolean = false
  private val triggers: MutableList<PolySymbol> = ArrayList()

  fun required() {
    required = true
  }

  fun optional() {
    required = false
  }

  fun priority(value: PolySymbol.Priority) {
    priority = value
  }

  /** Allows the parameter only once in its block. */
  fun unique() {
    isUnique = true
  }

  /** Makes the parameter a keyword without an expression, such as `hydrate never`. */
  fun noContent() {
    hasContent = false
  }

  /** Hides the other JS symbols and keywords in the parameter. */
  fun exclusiveForJs() {
    isExclusiveForJs = true
  }

  /** Adds a trigger of the `on` parameter of `@defer`, such as `viewport`. */
  fun trigger(name: String, body: Angular2StaticDeferOnTriggerBuilder.() -> Unit) {
    triggers.add(Angular2StaticDeferOnTriggerBuilder(name).apply(body).build())
  }

  internal fun build(): Angular2BlockParameterSymbol =
    Angular2StaticBlockParameterSymbol(name, descriptionKey, docUrl, required, priority, isUnique, hasContent, isExclusiveForJs,
                                       triggers.sortedBy { it.name })
}

internal class Angular2StaticDeferOnTriggerBuilder(name: String) : Angular2StaticBlockSymbolBuilder(name) {
  private var parameter: String? = null
  private var isParameterRequired: Boolean = false

  /** Sets the name of the parameter of the trigger, such as `template-reference-variable` of `viewport`. */
  fun parameter(name: String, required: Boolean = false) {
    parameter = name
    isParameterRequired = required
  }

  internal fun build(): PolySymbol =
    Angular2StaticDeferOnTriggerSymbol(name, descriptionKey, docUrl, parameter, isParameterRequired)
}

internal class Angular2StaticBlockImplicitVariableBuilder(name: String, private val type: String) : Angular2StaticBlockSymbolBuilder(name) {
  internal fun build(): PolySymbol =
    Angular2StaticBlockImplicitVariableSymbol(name, descriptionKey, docUrl, type)
}

private val EXCLUSIVE_JS_KINDS: Set<PolySymbolKind> = setOf(JS_SYMBOLS, JS_KEYWORDS)

private class Angular2StaticBlockSymbol(
  override val name: String,
  descriptionKey: String?,
  docUrl: String?,
  override val isPrimary: Boolean,
  override val primaryBlock: String?,
  override val isUnique: Boolean,
  private val order: String?,
  override val hasNestedSecondaryBlocks: Boolean,
  private val isExclusiveForJs: Boolean,
  override val parameters: List<Angular2BlockParameterSymbol>,
  override val parameterPrefixes: List<Angular2BlockParameterPrefixSymbol>,
  override val implicitVariables: List<PolySymbol>,
) : StaticWebSymbolBase(ANGULAR_CORE, descriptionKey, docUrl), Angular2HtmlBlockSymbol {

  override val kind: PolySymbolKind
    get() = NG_BLOCKS

  @PolySymbol.Property(PROP_IS_PRIMARY::class)
  private val isPrimaryProperty: Boolean?
    get() = isPrimary.orNull()

  @PolySymbol.Property(PROP_PRIMARY_BLOCK::class)
  private val primaryBlockProperty: String?
    get() = primaryBlock

  @PolySymbol.Property(PROP_UNIQUE::class)
  private val uniqueProperty: Boolean?
    get() = isUnique.orNull()

  @PolySymbol.Property(PROP_ORDER::class)
  private val orderProperty: String?
    get() = order

  @PolySymbol.Property(PROP_NESTED_SECONDARY_BLOCKS::class)
  private val nestedSecondaryBlocksProperty: Boolean?
    get() = hasNestedSecondaryBlocks.orNull()

  override val last: Boolean
    get() = order == "last"

  override val preferredLast: Boolean
    get() = order == "preferred-last"

  override fun getSymbols(kind: PolySymbolKind, params: PolySymbolListSymbolsQueryParams, stack: PolySymbolQueryStack): List<PolySymbol> =
    when (kind) {
      NG_BLOCK_PARAMETERS -> parameters
      NG_BLOCK_PARAMETER_PREFIXES -> parameterPrefixes
      JS_SYMBOLS -> implicitVariables
      else -> emptyList()
    }

  override fun isExclusiveFor(kind: PolySymbolKind): Boolean =
    isExclusiveForJs && kind in EXCLUSIVE_JS_KINDS

  override fun createPointer(): Pointer<Angular2StaticBlockSymbol> =
    Pointer.hardPointer(this)
}

private class Angular2StaticBlockParameterSymbol(
  override val name: String,
  descriptionKey: String?,
  docUrl: String?,
  private val required: Boolean?,
  override val priority: PolySymbol.Priority?,
  override val isUnique: Boolean,
  override val hasContent: Boolean,
  private val isExclusiveForJs: Boolean,
  override val triggers: List<PolySymbol>,
) : StaticWebSymbolBase(ANGULAR_CORE, descriptionKey, docUrl), Angular2BlockParameterSymbol {

  private val jsSymbols: List<PolySymbol> =
    if (triggers.isEmpty()) emptyList() else listOf(Angular2StaticDeferOnTriggerPatternSymbol)

  override val kind: PolySymbolKind
    get() = NG_BLOCK_PARAMETERS

  override val modifiers: Set<PolySymbolModifier>
    get() = when (required) {
      true -> REQUIRED
      false -> OPTIONAL
      null -> emptySet()
    }

  @PolySymbol.Property(PROP_UNIQUE::class)
  private val uniqueProperty: Boolean?
    get() = isUnique.orNull()

  @PolySymbol.Property(PROP_NO_CONTENT::class)
  private val noContentProperty: Boolean?
    get() = (!hasContent).orNull()

  override fun getSymbols(kind: PolySymbolKind, params: PolySymbolListSymbolsQueryParams, stack: PolySymbolQueryStack): List<PolySymbol> =
    when (kind) {
      JS_SYMBOLS -> jsSymbols
      NG_DEFER_ON_TRIGGERS -> triggers
      else -> emptyList()
    }

  override fun isExclusiveFor(kind: PolySymbolKind): Boolean =
    isExclusiveForJs && kind in EXCLUSIVE_JS_KINDS

  override fun createPointer(): Pointer<Angular2StaticBlockParameterSymbol> =
    Pointer.hardPointer(this)

  private companion object {
    val REQUIRED: Set<PolySymbolModifier> = setOf(PolySymbolModifier.REQUIRED)
    val OPTIONAL: Set<PolySymbolModifier> = setOf(PolySymbolModifier.OPTIONAL)
  }
}

private class Angular2StaticBlockParameterPrefixSymbol(
  override val name: String,
  descriptionKey: String?,
  docUrl: String?,
  override val parameters: List<Angular2BlockParameterSymbol>,
) : StaticWebSymbolBase(ANGULAR_CORE, descriptionKey, docUrl), Angular2BlockParameterPrefixSymbol {

  override val kind: PolySymbolKind
    get() = NG_BLOCK_PARAMETER_PREFIXES

  override fun getSymbols(kind: PolySymbolKind, params: PolySymbolListSymbolsQueryParams, stack: PolySymbolQueryStack): List<PolySymbol> =
    if (kind == NG_BLOCK_PARAMETERS) parameters else emptyList()

  override fun createPointer(): Pointer<Angular2StaticBlockParameterPrefixSymbol> =
    Pointer.hardPointer(this)
}

private class Angular2StaticDeferOnTriggerSymbol(
  override val name: String,
  descriptionKey: String?,
  docUrl: String?,
  private val parameter: String?,
  private val isParameterRequired: Boolean,
) : StaticWebSymbolBase(ANGULAR_CORE, descriptionKey, docUrl) {

  override val kind: PolySymbolKind
    get() = NG_DEFER_ON_TRIGGERS

  @PolySymbol.Property(JsSymbolKindProperty::class)
  private val jsKind: JsSymbolSymbolKind
    get() = JsSymbolSymbolKind.Function

  @PolySymbol.Property(PROP_PARAMETER::class)
  private val parameterProperty: String?
    get() = parameter

  @PolySymbol.Property(PROP_PARAMETER_REQUIRED::class)
  private val parameterRequiredProperty: Boolean?
    get() = isParameterRequired.orNull()
}

/**
 * The JS symbol that makes the `@defer` triggers available as JS symbols in the `on` parameter.
 */
private object Angular2StaticDeferOnTriggerPatternSymbol : StaticWebSymbolBase(ANGULAR_CORE, null, null), PolySymbolWithPattern {

  private const val NAME = "Angular @defer on trigger"

  override val kind: PolySymbolKind
    get() = JS_SYMBOLS

  override val name: String
    get() = NAME

  override val pattern: PolySymbolPattern = polySymbolPattern {
    group {
      symbols { from(NG_DEFER_ON_TRIGGERS) }
      symbolReference(NAME)
    }
  }
}

/**
 * An implicit variable of a block. The symbol keeps its JS type as text,
 * and the type support of [Angular2StaticSymbolTypeSupport] resolves it, if the type support is available.
 */
private class Angular2StaticBlockImplicitVariableSymbol(
  override val name: String,
  descriptionKey: String?,
  docUrl: String?,
  /** The JS type of the variable in the TypeScript syntax. */
  private val type: String,
) : StaticWebSymbolBase(ANGULAR_CORE, descriptionKey, docUrl) {

  override val kind: PolySymbolKind
    get() = JS_SYMBOLS

  @PolySymbol.Property(TypeSupportProperty::class)
  private val typeSupport: PolySymbolTypeSupport?
    get() = Angular2StaticSymbolTypeSupport.getInstance().typeSupport

  override fun <T : Any> get(property: PolySymbolProperty<T>): T? {
    val typeSupport = typeSupport
    return if (typeSupport != null && property == typeSupport.typeProperty)
      property.tryCast(typeSupport.resolve(listOf(PolySymbolTypeSupport.TypeReference.create(null, type))))
    else
      super.get(property)
  }
}

/** Gives `true` for `true`, and `null` for `false`, so that a property is present only if it is set. */
private fun Boolean.orNull(): Boolean? =
  if (this) true else null
