// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web.scopes

import com.intellij.javascript.JSTypeEngineEvaluation
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider.withTypeEvaluationLocation
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil
import com.intellij.lang.javascript.psi.types.JSCompositeTypeFactory
import com.intellij.lang.javascript.psi.types.JSStringLiteralTypeImpl
import com.intellij.lang.javascript.psi.types.JSTypeComparingContextService
import com.intellij.lang.javascript.psi.types.JSTypeSource
import com.intellij.lang.javascript.psi.types.guard.TypeScriptTypeRelations
import com.intellij.lang.javascript.psi.types.primitives.JSPrimitiveType
import com.intellij.lang.javascript.psi.types.primitives.JSStringTypeImpl
import com.intellij.lang.javascript.psi.types.typescript.TypeScriptCompilerType
import com.intellij.lang.typescript.tsc.tskotlin.TSKotlinProjectService
import com.intellij.model.Pointer
import com.intellij.model.Symbol
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.RecursionManager
import com.intellij.platform.backend.navigation.NavigationTarget
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbol.HideFromCompletionProperty
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.PolySymbolModifier
import com.intellij.polySymbols.PolySymbolProperty
import com.intellij.polySymbols.html.HTML_ATTRIBUTES
import com.intellij.polySymbols.html.HtmlAttributeValueProperty
import com.intellij.polySymbols.html.PolySymbolHtmlAttributeValue
import com.intellij.polySymbols.html.StandardHtmlSymbol
import com.intellij.polySymbols.html.elements.HtmlElementSymbolDescriptor
import com.intellij.polySymbols.html.getHtmlAttributeValue
import com.intellij.polySymbols.js.jsType
import com.intellij.polySymbols.js.types.TypeScriptSymbolTypeSupport
import com.intellij.polySymbols.query.PolySymbolQueryExecutorFactory
import com.intellij.polySymbols.query.PolySymbolWithPattern
import com.intellij.polySymbols.search.PsiLinkedPolySymbol
import com.intellij.polySymbols.utils.PolySymbolDelegate
import com.intellij.polySymbols.utils.PolySymbolScopeWithCache
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.createSmartPointer
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.xml.XmlTag
import com.intellij.util.ThreeState
import com.intellij.util.asSafely
import com.intellij.util.containers.mapSmartSet
import org.angular2.codeInsight.attributes.Angular2AttributeValueProvider
import org.angular2.codeInsight.config.Angular2Compiler.isStrictTemplates
import org.angular2.entities.Angular2DirectiveProperty
import org.angular2.web.NG_DIRECTIVE_ATTRIBUTE_SELECTORS
import org.angular2.web.NG_DIRECTIVE_INPUTS
import org.angular2.web.NG_DIRECTIVE_ONE_TIME_BINDINGS
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import kotlin.jvm.optionals.getOrNull

internal class OneTimeBindingsScope(tag: XmlTag) : PolySymbolScopeWithCache<XmlTag, Unit>(tag.project, tag, Unit) {

  override fun provides(kind: PolySymbolKind): Boolean =
    kind == NG_DIRECTIVE_ONE_TIME_BINDINGS

  override fun initialize(consumer: (PolySymbol) -> Unit, cacheDependencies: MutableSet<Any>) {
    val queryExecutor = PolySymbolQueryExecutorFactory.create(dataHolder)
    val scope = dataHolder.descriptor?.asSafely<HtmlElementSymbolDescriptor>()
                  ?.symbol?.queryScope
                ?: emptyList()
    val attributeSelectors = queryExecutor
      .listSymbolsQuery(NG_DIRECTIVE_ATTRIBUTE_SELECTORS, expandPatterns = true)
      .additionalScope(scope)
      .run()
      .plus(queryExecutor
              .listSymbolsQuery(HTML_ATTRIBUTES, expandPatterns = false)
              .additionalScope(scope)
              .exclude(PolySymbolModifier.VIRTUAL, PolySymbolModifier.ABSTRACT)
              .run()
              .filterIsInstance<StandardHtmlSymbol>()
      )
      .filter { it.getHtmlAttributeValue(dataHolder)?.required == false }
      .mapSmartSet { it.name }

    val isStrictTemplates = isStrictTemplates(dataHolder)
    for (input in queryExecutor
      .listSymbolsQuery(NG_DIRECTIVE_INPUTS, expandPatterns = false)
      .additionalScope(scope)
      .run()
    ) {
      if (input is PolySymbolWithPattern) continue
      val requiresValue = !attributeSelectors.contains(input.name)
      if (isStrictTemplates) {
        consumer(Angular2OneTimeBinding(input, dataHolder, requiresValue, strictTemplates = true))
      }
      else if (withTypeEvaluationLocation(dataHolder) { isOneTimeBindingProperty(input) }) {
        consumer(Angular2OneTimeBinding(input, dataHolder, requiresValue, strictTemplates = false))
      }
    }

    cacheDependencies.add(PsiModificationTracker.MODIFICATION_COUNT)
  }

  override fun createPointer(): Pointer<out PolySymbolScopeWithCache<XmlTag, Unit>> {
    val tagPtr = dataHolder.createSmartPointer()
    return Pointer {
      tagPtr.dereference()?.let { OneTimeBindingsScope(it) }
    }
  }

  companion object {

    object Angular2DelegatePriorityProperty : PolySymbolProperty<PolySymbol.Priority>("ng-delegate-priority", PolySymbol.Priority::class.java)

    private val ONE_TIME_BINDING_EXCLUDES = listOf(Angular2AttributeValueProvider.NG_CLASS_ATTR)
    private val STRING_TYPE: JSType = JSStringTypeImpl.STRING_EMPTY_EXPLICIT_TYPE

    @JvmStatic
    fun isOneTimeBindingProperty(property: PolySymbol): Boolean {
      if (ONE_TIME_BINDING_EXCLUDES.contains(property.name) || NG_DIRECTIVE_INPUTS != property.kind) {
        return false
      }
      if ((property as? Angular2DirectiveProperty)?.virtualProperty == true) return true
      val source = (property as? PsiLinkedPolySymbol)?.linkedElement ?: return true

      val cache = CachedValuesManager.getCachedValue(source) {
        CachedValueProvider.Result.create(ConcurrentHashMap<PolySymbol, Boolean>(),
                                          PsiModificationTracker.MODIFICATION_COUNT)
      }
      cache[property]?.let { return it }
      // The map is not a cached value, so it needs the stamp to skip a result that a recursion prevention cut.
      val stamp = RecursionManager.markStack()
      val result = property.jsType?.let { type ->
        withTypeEvaluationLocation(source) {
          expandStringLiteralTypes(type).isDirectlyAssignableType(
            STRING_TYPE, JSTypeComparingContextService.createProcessingContextWithCache(source))
        }
      } ?: true
      if (stamp.mayCacheNow()) {
        cache[property] = result
      }
      return result
    }

    /** The key of the attribute value of a one-time binding in the cache of a template file. */
    private data class AttributeValueKey(
      val delegate: PolySymbol,
      val requiresValue: Boolean,
      val strictTemplates: Boolean,
      val typeEngineCacheKey: Any?,
      val configFile: PsiFile?,
    )

    private fun expandStringLiteralTypes(type: JSType): JSType =
      TypeScriptTypeRelations.expandAndOptimizeTypeRecursive(type, null)
        .let { (it as? TypeScriptCompilerType)?.asJSType(false) ?: it }
        .transformTypeHierarchy { toApply -> if (toApply is JSPrimitiveType) STRING_TYPE else toApply }
  }

  /**
   * A one-time binding of the input [delegate].
   * With [strictTemplates], the scope gives a binding for each input, and the one-time binding check runs only when a caller
   * reads [resolveOnly]: the code completion and the attribute value of a matched attribute.
   */
  private class Angular2OneTimeBinding(
    override val delegate: PolySymbol,
    val typeEvaluationLocation: PsiElement,
    val requiresValue: Boolean,
    val strictTemplates: Boolean,
  ) : PolySymbolDelegate<PolySymbol>, PsiLinkedPolySymbol {

    /** True when the input does not accept a string in strict templates. The binding then only resolves the attribute name. */
    private val resolveOnly: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
      strictTemplates && !withTypeEvaluationLocation(typeEvaluationLocation) { isOneTimeBindingProperty(delegate) }
    }

    override val linkedElement: PsiElement?
      get() = (delegate as? PsiLinkedPolySymbol)?.linkedElement

    override val kind: PolySymbolKind
      get() = NG_DIRECTIVE_ONE_TIME_BINDINGS

    override val priority: PolySymbol.Priority
      get() = PolySymbol.Priority.LOW

    @PolySymbol.Property(HideFromCompletionProperty::class)
    val hideFromCompletion: Boolean
      get() = resolveOnly

    @PolySymbol.Property(Angular2DelegatePriorityProperty::class)
    private val delegatePriority: PolySymbol.Priority?
      get() = super<PolySymbolDelegate>.priority

    override val modifiers: Set<PolySymbolModifier>
      get() = super<PolySymbolDelegate>.modifiers.asSequence()
        // Even though an input property might be required,
        // we need to do the check through AngularMissingRequiredDirectiveInputBindingInspection
        .filter { it != PolySymbolModifier.REQUIRED }
        .plus(PolySymbolModifier.OPTIONAL)
        .toSet()

    /**
     * The attribute value of the binding. The bindings of the same input in a template file share the value,
     * so the type checks of the input run once for the file and not once for each element.
     */
    @PolySymbol.Property(HtmlAttributeValueProperty::class)
    private val attributeValue: PolySymbolHtmlAttributeValue? by lazy(LazyThreadSafetyMode.PUBLICATION) {
      withTypeEvaluationLocation(typeEvaluationLocation) {
        getCachedAttributeValue()
      }
    }

    /**
     * Returns the attribute value from the cache of the template file.
     * The cache key also holds the type engine context and the config file of the current type evaluation.
     */
    private fun getCachedAttributeValue(): PolySymbolHtmlAttributeValue? {
      val file = typeEvaluationLocation.containingFile ?: return computeAttributeValue()
      val cache = CachedValuesManager.getCachedValue(file) {
        CachedValueProvider.Result.create(ConcurrentHashMap<AttributeValueKey, Optional<PolySymbolHtmlAttributeValue>>(),
                                          PsiModificationTracker.MODIFICATION_COUNT,
                                          TSKotlinProjectService.getInstance(file.project).modificationTracker)
      }
      val key = AttributeValueKey(delegate, requiresValue, strictTemplates, JSTypeEngineEvaluation.typeEngineCacheKey(),
                                  JSTypeEvaluationLocationProvider.typeEvaluationConfigFile)
      cache[key]?.let { return it.getOrNull() }
      // The map is not a cached value, so it needs the stamp to skip a result that a recursion prevention cut.
      val stamp = RecursionManager.markStack()
      val result = computeAttributeValue()
      if (stamp.mayCacheNow()) {
        cache.putIfAbsent(key, Optional.ofNullable(result))
      }
      return result
    }

    private fun computeAttributeValue(): PolySymbolHtmlAttributeValue? =
      if (isStrictTemplates(this.psiContext)) {
        PolySymbolHtmlAttributeValue.create(
          PolySymbolHtmlAttributeValue.Kind.PLAIN,
          PolySymbolHtmlAttributeValue.Type.COMPLEX,
          !resolveOnly && !JSResolveUtil.isAssignableJSType(
            jsType, JSStringLiteralTypeImpl("", false, JSTypeSource.EXPLICITLY_DECLARED), null),
          null,
          TypeScriptSymbolTypeSupport.extractEnumLikeType(jsType)
        )
      }
      else {
        val isBoolean = TypeScriptSymbolTypeSupport.isBoolean(jsType)
        when {
          isBoolean != ThreeState.NO -> {
            PolySymbolHtmlAttributeValue.create(
              PolySymbolHtmlAttributeValue.Kind.PLAIN,
              PolySymbolHtmlAttributeValue.Type.COMPLEX, false,
              null,
              JSCompositeTypeFactory.createUnionType(
                JSTypeSource.EXPLICITLY_DECLARED,
                if (isBoolean == ThreeState.UNSURE)
                  TypeScriptSymbolTypeSupport.extractEnumLikeType(jsType)
                else
                  null,
                JSStringLiteralTypeImpl(name, false, JSTypeSource.EXPLICITLY_DECLARED),
                JSStringLiteralTypeImpl("true", false, JSTypeSource.EXPLICITLY_DECLARED),
                JSStringLiteralTypeImpl("false", false, JSTypeSource.EXPLICITLY_DECLARED)
              ))
          }
          !requiresValue -> PolySymbolHtmlAttributeValue.create(required = false)
          else -> null
        }
      }

    override fun createPointer(): Pointer<Angular2OneTimeBinding> {
      val delegatePtr = this.delegate.createPointer()
      val evaluationLocationPtr = this.typeEvaluationLocation.createSmartPointer()
      val requiresValue = this.requiresValue
      val strictTemplates = this.strictTemplates
      return Pointer {
        val delegate = delegatePtr.dereference() ?: return@Pointer null
        val evaluationLocation = evaluationLocationPtr.dereference() ?: return@Pointer null
        Angular2OneTimeBinding(delegate, evaluationLocation, requiresValue, strictTemplates)
      }
    }

    override fun isEquivalentTo(symbol: Symbol): Boolean =
      super<PsiLinkedPolySymbol>.isEquivalentTo(symbol)
      || delegate.isEquivalentTo(symbol)

    override fun equals(other: Any?): Boolean =
      other is Angular2OneTimeBinding
      && other.delegate == delegate
      && other.requiresValue == requiresValue

    override fun hashCode(): Int =
      31 * delegate.hashCode() + requiresValue.hashCode()

    override fun getNavigationTargets(project: Project): Collection<NavigationTarget> =
      super<PolySymbolDelegate>.getNavigationTargets(project)

    override val psiContext: PsiElement?
      get() = super<PolySymbolDelegate>.psiContext

  }
}