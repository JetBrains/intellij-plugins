// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.entities

import com.intellij.javascript.JSTypeEngineEvaluation.forceTSKotlinTypeEngine
import com.intellij.javascript.JSTypeEngineEvaluation.isTSKotlinForced
import com.intellij.javascript.typeEngine.JSTypeEngineMode
import com.intellij.javascript.typeEngine.getJSType
import com.intellij.javascript.typeEngine.getProperties
import com.intellij.javascript.typeEngine.getTypeofTSType
import com.intellij.lang.javascript.psi.JSArgumentList
import com.intellij.lang.javascript.psi.JSArrayLiteralExpression
import com.intellij.lang.javascript.psi.JSCallExpression
import com.intellij.lang.javascript.psi.JSElement
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression
import com.intellij.lang.javascript.psi.JSProperty
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.ecma6.ES6Decorator
import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.lang.javascript.psi.ecma6.TypeScriptField
import com.intellij.lang.javascript.psi.ecma6.TypeScriptFunctionSignature
import com.intellij.lang.typescript.tsc.tskotlin.TSKotlinProjectService
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.contextOfType
import com.intellij.psi.util.parentOfType
import com.intellij.util.asSafely
import org.angular2.Angular2DecoratorUtil
import org.angular2.Angular2DecoratorUtil.DIRECTIVE_PROP
import org.angular2.Angular2DecoratorUtil.HOST_DIRECTIVES_PROP
import org.angular2.entities.ivy.Angular2IvyEntity
import org.angular2.entities.metadata.psi.Angular2MetadataEntity
import org.angular2.entities.source.Angular2PropertyInfo
import org.angular2.entities.source.Angular2SourceEntity
import org.angular2.index.getFunctionNameFromIndex
import org.angular2.lang.Angular2LangUtil
import org.angular2.lang.selector.Angular2DirectiveSimpleSelector
import org.angular2.lang.selector.Angular2DirectiveSimpleSelector.ParseException
import org.angular2.signals.Angular2SignalUtils.INPUT_FUN
import org.angular2.signals.Angular2SignalUtils.MODEL_FUN
import org.angular2.signals.Angular2SignalUtils.OUTPUT_FROM_OBSERVABLE_FUN
import org.angular2.signals.Angular2SignalUtils.OUTPUT_FUN
import org.jetbrains.annotations.NonNls
import kotlin.math.max

object Angular2EntityUtils {

  @NonNls
  const val ELEMENT_REF: String = "ElementRef"

  @NonNls
  const val TEMPLATE_REF: String = "TemplateRef"

  @NonNls
  const val VIEW_CONTAINER_REF: String = "ViewContainerRef"

  const val NG_ACCEPT_INPUT_TYPE_PREFIX: String = "ngAcceptInputType_"

  private const val INDEX_ELEMENT_NAME_PREFIX = ">"
  const val anyElementDirectiveIndexName: String = "E"
  private const val INDEX_ATTRIBUTE_NAME_PREFIX = "="

  @JvmStatic
  fun getPipeTransformMembers(cls: TypeScriptClass): Collection<JSElement> =
    cls.jsType
      .asRecordType()
      .properties
      .asSequence()
      .filter { Angular2EntitiesProvider.TRANSFORM_METHOD == it.memberName }
      .flatMap { it.memberSource.allSourceElements }
      .filterIsInstance<JSElement>()
      .toList()
      .let { list ->
        list.filter { it !is TypeScriptFunctionSignature }
          .ifEmpty { list }
      }

  @JvmStatic
  fun parsePropertyMapping(property: String, element: PsiElement?): Pair<String, Angular2PropertyInfo> {
    val ind = property.indexOf(':')
    return if (ind > 0) {
      val startIndex = StringUtil.skipWhitespaceForward(property, ind + 1)
      val endIndex = max(startIndex, StringUtil.skipWhitespaceBackward(property, property.length))
      Pair(
        property.substring(0, ind).trim(),
        Angular2PropertyInfo(property.substring(startIndex, endIndex), false, element, element,
                             declarationRange = if (element == null) null else TextRange(1 + startIndex, 1 + endIndex))
      )
    }
    else
      Pair(property.trim { it <= ' ' },
           Angular2PropertyInfo(property.trim { it <= ' ' }, false, element, element, declarationRange = null))
  }

  @JvmStatic
  fun getPropertyDeclarationOrReferenceKindAndDirective(
    context: PsiElement?,
    declaration: Boolean,
  ): PropertyDeclarationOrReferenceInfo? {
    val contextParent = context?.parent ?: return null
    val parent = contextParent.let { parent ->
      if (parent is JSProperty)
        parent.takeIf { property ->
          property.name == Angular2DecoratorUtil.NAME_PROP
          || declaration && property.name == Angular2DecoratorUtil.ALIAS_PROP
        }?.parent?.parent
      else
        parent
    }

    val kind: String?
    val directiveDef: PsiElement?
    val hostDirective: Boolean
    val property: JSProperty?
    when (parent) {
      is JSArgumentList -> {
        if (!declaration && contextParent == parent) return null
        val owner = parent.parent?.parent
        kind = when (owner) {
          is ES6Decorator -> owner.decoratorName?.let {
            when (it) {
              Angular2DecoratorUtil.INPUT_DEC -> Angular2DecoratorUtil.INPUTS_PROP
              Angular2DecoratorUtil.OUTPUT_DEC -> Angular2DecoratorUtil.OUTPUTS_PROP
              else -> null
            }
          }
          is TypeScriptField -> {
            val functionName = parent.parent.asSafely<JSCallExpression>()
              ?.let { getFunctionNameFromIndex(it) }
              ?.takeWhile { it != '.' }
            when (functionName) {
              INPUT_FUN -> Angular2DecoratorUtil.INPUTS_PROP
              OUTPUT_FUN -> Angular2DecoratorUtil.OUTPUTS_PROP
              OUTPUT_FROM_OBSERVABLE_FUN -> Angular2DecoratorUtil.OUTPUTS_PROP
              MODEL_FUN -> MODEL_FUN
              else -> null
            }
          }
          else -> null
        }
        directiveDef = owner?.contextOfType<TypeScriptClass>(false)
        hostDirective = false
        property = null
      }
      is JSArrayLiteralExpression -> {
        property = parent.parent?.asSafely<JSProperty>()
        kind = property?.name?.takeIf { it == Angular2DecoratorUtil.INPUTS_PROP || it == Angular2DecoratorUtil.OUTPUTS_PROP }
               ?: return null
        val literal = property.parent?.asSafely<JSObjectLiteralExpression>()
        when (val literalContext = literal?.parent) {
          is JSArgumentList -> {
            directiveDef = literalContext.parent?.parent?.asSafely<ES6Decorator>()
            hostDirective = false
          }
          is JSArrayLiteralExpression -> {
            hostDirective = true
            val outerProperty = literalContext.parent?.asSafely<JSProperty>()?.takeIf { it.name == HOST_DIRECTIVES_PROP }
                                ?: return null
            if (declaration) {
              directiveDef = outerProperty.parentOfType<ES6Decorator>()
            }
            else {
              directiveDef = forceTSKotlinTypeEngine(disableKolar = true) {
                literal.findProperty(DIRECTIVE_PROP)
                  ?.getJSType(JSTypeEngineMode.Service)
                  ?.substitute()
                  ?.sourceElement
                  ?.asSafely<TypeScriptClass>()
              }
            }
          }
          else -> return null
        }
      }
      else -> return null
    }
    return PropertyDeclarationOrReferenceInfo(
      kind ?: return null,
      Angular2EntitiesProvider.getDirective(directiveDef) ?: return null,
      hostDirective,
      property
    )
  }

  @JvmStatic
  fun getElementDirectiveIndexName(elementName: String): String {
    return INDEX_ELEMENT_NAME_PREFIX + elementName
  }

  @JvmStatic
  fun isElementDirectiveIndexName(elementName: String): Boolean {
    return elementName.startsWith(INDEX_ELEMENT_NAME_PREFIX)
  }

  @JvmStatic
  fun getElementName(elementDirectiveIndexName: String): String {
    require(isElementDirectiveIndexName(elementDirectiveIndexName))
    return elementDirectiveIndexName.substring(1)
  }

  @JvmStatic
  fun getAttributeDirectiveIndexName(attributeName: String): String {
    return INDEX_ATTRIBUTE_NAME_PREFIX + attributeName
  }

  @JvmStatic
  fun isAttributeDirectiveIndexName(attributeName: String): Boolean {
    return attributeName.startsWith(INDEX_ATTRIBUTE_NAME_PREFIX)
  }

  @JvmStatic
  fun getAttributeName(attributeIndexName: String): String {
    require(isAttributeDirectiveIndexName(attributeIndexName))
    return attributeIndexName.substring(1)
  }

  @JvmStatic
  fun <T : Angular2Module> defaultChooseModule(modules: Collection<T>): T? {
    return modules.minByOrNull { it.getName() }
  }

  @JvmStatic
  fun getDirectiveIndexNames(selector: String): Set<String> {
    val selectors: List<Angular2DirectiveSimpleSelector>
    try {
      selectors = Angular2DirectiveSimpleSelector.parse(selector)
    }
    catch (_: ParseException) {
      return emptySet()
    }

    val result = HashSet<String>()
    val indexSelector = { sel: Angular2DirectiveSimpleSelector ->
      val elementName = sel.elementName
      if (StringUtil.isEmpty(elementName) || "*" == elementName) {
        result.add(INDEX_ELEMENT_NAME_PREFIX)
      }
      else {
        result.add(INDEX_ELEMENT_NAME_PREFIX + elementName!!)
        result.add(anyElementDirectiveIndexName)
      }
      for (attrName in sel.attrNames) {
        result.add(INDEX_ATTRIBUTE_NAME_PREFIX + attrName)
      }
    }
    for (sel in selectors) {
      indexSelector(sel)
      sel.notSelectors.forEach(indexSelector)
    }
    return result
  }

  @JvmStatic
  fun toString(element: Angular2Element): String {
    val sourceKind: String
    when (element) {
      is Angular2SourceEntity -> sourceKind = "source"
      is Angular2MetadataEntity<*> -> sourceKind = "metadata"
      is Angular2IvyEntity<*> -> sourceKind = "ivy"
      else -> sourceKind = "unknown"
    }
    if (element is Angular2Directive) {
      val result = StringBuilder()
      result.append(element.getName())
        .append(" <")
        .append(sourceKind)
        .append(' ')
      if (element.isComponent) {
        result.append("component")
      }
      else {
        val kind = element.directiveKind
        if (kind.isStructural) {
          if (kind.isRegular) {
            result.append("directive/")
          }
          result.append("template")
        }
        else {
          result.append("directive")
        }
      }
      result.append(">")
        .append(": selector=")
        .append(element.selector.text)
      if (element is Angular2Component && !element.ngContentSelectors.isEmpty()) {
        result.append("; ngContentSelectors=")
        result.append(element.ngContentSelectors)
      }
      if (!element.exportAs.isEmpty()) {
        result.append("; exportAs=")
          .append(StringUtil.join(element.exportAs.mapNotNull { (key, value) -> key.takeIf { value.directive === element } }, ","))
      }
      result.append("; inputs=")
        .append(element.inputs.toString())
        .append("; outputs=")
        .append(element.outputs.toString())
        .append("; inOuts=")
        .append(element.inOuts.toString())

      if (!element.attributes.isEmpty()) {
        result.append("; attributes=")
          .append(element.attributes)
      }
      if (!element.hostDirectives.isEmpty()) {
        result.append("; hostDirectives=")
          .append(element.hostDirectives.mapNotNull { it.directive }.render())
      }

      return result.toString()
    }
    else return when (element) {
      is Angular2Pipe -> element.getName() + " <" + sourceKind + " pipe>"
      is Angular2DirectiveProperty -> element.name + (if (element.required) " <required>" else "")
      is Angular2DirectiveAttribute -> element.name
      is Angular2Module -> element.getName() +
                           " <" + sourceKind + " module>: " +
                           "imports=[" + element.imports.render() + "]; " +
                           "declarations=[" + element.declarations.render() + "]; " +
                           "exports=[" + element.exports.render() + "]; " +
                           "scopeFullyResolved=" + element.isScopeFullyResolved + "; " +
                           "exportsFullyResolved=" + element.areExportsFullyResolved()
      else -> element.javaClass.name + "@" + Integer.toHexString(element.hashCode())
    }
  }

  @JvmStatic
  fun isImportableEntity(entity: Angular2Entity): Boolean {
    return entity is Angular2Module || entity is Angular2Declaration && entity.isStandalone
  }

  /**
   * Calls `moduleConsumer` for each NgModule, ignoring Components, Directives & Pipes.
   *
   * @see .forEachEntity
   */
  @JvmStatic
  fun forEachModule(
    entities: Iterable<Angular2Entity>,
    moduleConsumer: (Angular2Module) -> Unit,
  ) {
    forEachEntity(entities, moduleConsumer) {}
  }

  /**
   * Calls `moduleConsumer` for each NgModule, or `declarationConsumer` for each Component, Directive, or Pipe.
   *
   * @see .forEachModule
   */
  @JvmStatic
  fun forEachEntity(
    entities: Iterable<Angular2Entity>,
    moduleConsumer: (Angular2Module) -> Unit,
    declarationConsumer: (Angular2Declaration) -> Unit,
  ) {
    entities.forEach { entity ->
      when (entity) {
        is Angular2Module -> moduleConsumer(entity)
        is Angular2Declaration -> declarationConsumer(entity)
      }
    }
  }

  fun isStandaloneDefault(context: PsiElement): Boolean =
    Angular2LangUtil.isAtLeastAngularVersion(context, Angular2LangUtil.AngularVersion.V_19)

  /** True when [clz] has the static member `ngAcceptInputType_[name]`, see [getAcceptInputTypes]. */
  fun hasAcceptInputType(clz: TypeScriptClass?, name: String): Boolean =
    clz != null && getAcceptInputTypes(clz).containsKey(name)

  /** The type of the static member `ngAcceptInputType_[name]` of [clz], see [getAcceptInputTypes]. */
  fun jsTypeFromAcceptInputType(clz: TypeScriptClass?, name: String): JSType? =
    clz?.let { getAcceptInputTypes(it)[name] }

  /**
   * The types of the static `ngAcceptInputType_*` members of [clz], by the input name after the prefix.
   * One request lists the static members of [clz]. The template transpiler uses them, so the types come from a program without Kolar.
   * An outer approximate, stub-safe or JavaScript-only context keeps the built-in type engine, see [forceTSKotlinTypeEngine].
   * Then the types are not cached, so the cache holds only the types of the TSKotlin program.
   * The cache also depends on [TSKotlinProjectService.modificationTracker], because a change can revoke the checker of the types.
   * The map is a [HashMap], so the idempotence check compares only its size and not the service types.
   */
  private fun getAcceptInputTypes(clz: TypeScriptClass): Map<String, JSType?> =
    forceTSKotlinTypeEngine(clz, disableKolar = true) {
      if (isTSKotlinForced())
        CachedValuesManager.getCachedValue(clz) {
          CachedValueProvider.Result.create(computeAcceptInputTypes(clz), PsiModificationTracker.MODIFICATION_COUNT,
                                            TSKotlinProjectService.getInstance(clz.project).modificationTracker)
        }
      else
        computeAcceptInputTypes(clz)
    }

  private fun computeAcceptInputTypes(clz: TypeScriptClass): Map<String, JSType?> {
    val types = HashMap<String, JSType?>()
    clz.getTypeofTSType()?.getProperties()?.forEach { symbol ->
      val name = symbol.escapedName
      if (name.startsWith(NG_ACCEPT_INPUT_TYPE_PREFIX)) {
        types[name.substring(NG_ACCEPT_INPUT_TYPE_PREFIX.length)] = symbol.getType()?.asJSType()
      }
    }
    return types
  }

  private fun Collection<Angular2Entity>.render(): String =
    this.asSequence().map { it.getName() }.sorted().joinToString(", ")

  data class PropertyDeclarationOrReferenceInfo(
    val kind: String,
    val directive: Angular2Directive,
    val hostDirective: Boolean,
    val property: JSProperty?,
  )

}
