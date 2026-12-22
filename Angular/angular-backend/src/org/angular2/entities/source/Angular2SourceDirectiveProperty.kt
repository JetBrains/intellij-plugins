// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.entities.source

import com.intellij.javascript.JSTypeEngineEvaluation.forceTSKotlinTypeEngine
import com.intellij.javascript.JSTypeEngineEvaluation.isTSKotlinForced
import com.intellij.javascript.typeEngine.JSTypeEngineMode
import com.intellij.javascript.typeEngine.getJSType
import com.intellij.javascript.typeEngine.getTSType
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider.withTypeEvaluationLocation
import com.intellij.lang.javascript.psi.JSCallExpression
import com.intellij.lang.javascript.psi.JSElementBase
import com.intellij.lang.javascript.psi.JSLiteralExpression
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression
import com.intellij.lang.javascript.psi.JSProperty
import com.intellij.lang.javascript.psi.JSRecordType
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.lang.javascript.psi.ecma6.TypeScriptField
import com.intellij.lang.javascript.psi.types.guard.JSTypeGuardUtil
import com.intellij.lang.javascript.psi.types.primitives.JSPrimitiveType
import com.intellij.lang.javascript.psi.util.JSStubBasedPsiTreeUtil.isStubBased
import com.intellij.lang.typescript.tsc.tskotlin.TSKotlinProjectService
import com.intellij.model.Pointer
import com.intellij.navigation.SymbolNavigationService
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.RecursionManager
import com.intellij.openapi.util.TextRange
import com.intellij.platform.backend.navigation.NavigationTarget
import com.intellij.polySymbols.PolySymbolApiStatus
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.js.apiStatus
import com.intellij.polySymbols.search.PsiLinkedPolySymbol
import com.intellij.polySymbols.utils.PolySymbolDeclaredInPsi
import com.intellij.polySymbols.utils.coalesceApiStatus
import com.intellij.polySymbols.utils.coalesceWith
import com.intellij.psi.PsiElement
import com.intellij.psi.createSmartPointer
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.util.applyIf
import com.intellij.util.asSafely
import org.angular2.entities.Angular2ClassBasedDirectiveProperty
import org.angular2.entities.Angular2EntityUtils
import org.angular2.entities.source.Angular2SourceDirective.Companion.getPropertySources
import org.angular2.lang.expr.service.tcb.R3Identifiers
import org.angular2.lang.types.Angular2TypeUtils
import org.angular2.web.NG_DIRECTIVE_OUTPUTS
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import kotlin.jvm.optionals.getOrNull

abstract class Angular2SourceDirectiveProperty(
  override val owner: TypeScriptClass,
  protected val signature: JSRecordType.PropertySignature,
  override val kind: PolySymbolKind,
  override val name: String,
  override val required: Boolean,
  override val isSignalProperty: Boolean,
  val declarationSource: PsiElement?,
) : Angular2ClassBasedDirectiveProperty {

  companion object {
    fun create(
      owner: TypeScriptClass,
      signature: JSRecordType.PropertySignature,
      kind: PolySymbolKind,
      info: Angular2PropertyInfo,
    ): Angular2SourceDirectiveProperty =
      if (info.declarationRange == null || info.declaringElement == null)
        Angular2SourceFieldDirectiveProperty(
          owner, signature, kind, info.name, info.required, info.isSignalProperty,
          info.declarationSource?.takeIf { isStubBased(it) }
        )
      else
        Angular2SourceMappedDirectiveProperty(
          owner, signature, kind, info.name, info.required, info.isSignalProperty,
          info.declarationSource?.takeIf { isStubBased(it) },
          info.declaringElement, info.declarationRange
        )
  }

  override val fieldName: String
    get() = signature.memberName

  override val type: JSType?
    get() = if (kind == NG_DIRECTIVE_OUTPUTS)
      typeFromSignal ?: super.type
    else
      super.type

  override val rawJsType: JSType?
    get() = typeFromSignal
            ?: transformParameterType
            ?: withTypeEvaluationLocation(owner) {
              signature.setterJSType ?: signature.jsType
            }?.applyIf(signature.isOptional) {
              JSTypeGuardUtil.wrapWithUndefined(this, this.getSource())!!
            }

  override val virtualProperty: Boolean
    get() = false

  override val apiStatus: PolySymbolApiStatus
    get() = coalesceApiStatus(sources) { (it as? JSElementBase)?.apiStatus }.coalesceWith(owner.apiStatus)

  val sources: List<PsiElement>
    get() {
      val sources = getPropertySources(signature.memberSource.singleElement)
      val decorated = sources.filter { s -> s.attributeList?.decorators?.isNotEmpty() ?: false }
      return when {
        !decorated.isEmpty() -> decorated
        !sources.isEmpty() -> sources
        else -> listOf<PsiElement>(owner)
      }
    }

  override fun toString(): String {
    return Angular2EntityUtils.toString(this)
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other == null || javaClass != other.javaClass) return false
    val property = other as Angular2SourceDirectiveProperty?
    return (owner == property!!.owner
            && signature.memberName == property.signature.memberName
            && name == property.name
            && kind == property.kind
            && required == property.required
           )
  }

  override fun hashCode(): Int {
    var result = owner.hashCode()
    result = 31 * result + signature.memberName.hashCode()
    result = 31 * result + name.hashCode()
    result = 31 * result + kind.hashCode()
    result = 31 * result + required.hashCode()
    return result
  }

  abstract override fun createPointer(): Pointer<out Angular2SourceDirectiveProperty>

  override val objectInitializer: JSObjectLiteralExpression?
    get() = declarationSource as? JSObjectLiteralExpression
            ?: (declarationSource as? JSLiteralExpression)
              ?.context?.asSafely<JSProperty>()
              ?.context?.asSafely<JSObjectLiteralExpression>()

  /**
   * The write type of a signal property: the explicit type argument of the signal function call,
   * or the type of the brand member of the property type in the instance type of [owner].
   * A TSKotlin program without Kolar evaluates it with any type engine settings,
   * as for the type of `ngAcceptInputType_*`, see [Angular2EntityUtils.jsTypeFromAcceptInputType].
   * The class caches the type for each member, so all elements of a template share one type.
   * An outer approximate, stub-safe or JavaScript-only context keeps the built-in type engine, see [forceTSKotlinTypeEngine].
   * Then the type is not cached, so the cache holds only the types of the TSKotlin program.
   * The cache also depends on [TSKotlinProjectService.modificationTracker], because a change can revoke the checker of the types.
   */
  val typeFromSignal: JSType?
    get() {
      if (!isSignalProperty) return null
      return forceTSKotlinTypeEngine(owner, disableKolar = true) {
        if (!isTSKotlinForced()) return@forceTSKotlinTypeEngine computeTypeFromSignal()
        val cache = CachedValuesManager.getCachedValue(owner) {
          CachedValueProvider.Result.create(ConcurrentHashMap<String, Optional<JSType>>(), PsiModificationTracker.MODIFICATION_COUNT,
                                            TSKotlinProjectService.getInstance(owner.project).modificationTracker)
        }
        val name = signature.memberName
        cache[name]?.let { return@forceTSKotlinTypeEngine it.getOrNull() }
        // The map is not a cached value, so it needs the stamp to skip a result that a recursion prevention cut.
        val stamp = RecursionManager.markStack()
        val type = computeTypeFromSignal()
        if (stamp.mayCacheNow()) {
          cache.putIfAbsent(name, Optional.ofNullable(type))
        }
        type
      }
    }

  /** Runs inside [forceTSKotlinTypeEngine], see [typeFromSignal]. */
  private fun computeTypeFromSignal(): JSType? =
    signature.memberSource
      .singleElement.asSafely<TypeScriptField>()
      ?.initializerOrStub?.asSafely<JSCallExpression>()
      ?.typeArguments
      ?.takeIf { it.size == 1 }
      ?.getOrNull(0)
      ?.getJSType(JSTypeEngineMode.Service)
    ?: owner.getTSType()
      ?.getProperty(signature.memberName)
      ?.getType()
      ?.asJSType()
      ?.takeIf { it !is JSPrimitiveType }
      ?.asRecordType()
      ?.findPropertySignature(R3Identifiers.InputSignalBrandWriteType.name)
      ?.jsTypeWithOptionality

  private class Angular2SourceFieldDirectiveProperty(
    owner: TypeScriptClass,
    signature: JSRecordType.PropertySignature,
    kind: PolySymbolKind,
    name: String,
    required: Boolean,
    isSignalProperty: Boolean,
    declarationSource: PsiElement?,
  ) : Angular2SourceDirectiveProperty(owner, signature, kind, name, required, isSignalProperty, declarationSource),
      PsiLinkedPolySymbol {
    override val sourceElement: PsiElement
      get() = sources[0]

    override val linkedElement: PsiElement
      get() = sourceElement

    override fun getNavigationTargets(project: Project): Collection<NavigationTarget> {
      val sns = SymbolNavigationService.getInstance()
      return sources.map { s -> sns.psiElementNavigationTarget(s) }
    }

    override fun createPointer(): Pointer<Angular2SourceFieldDirectiveProperty> {
      val sourcePtr = owner.createSmartPointer()
      val propertyName = signature.memberName
      val name = this.name
      val kind = this.kind
      val required = this.required
      val isSignalProperty = this.isSignalProperty
      val declarationSourcePtr = declarationSource?.createSmartPointer()
      return Pointer {
        val source = sourcePtr.dereference()
                     ?: return@Pointer null
        val declarationSource = declarationSourcePtr?.let { it.dereference() ?: return@Pointer null }
        val propertySignature = Angular2TypeUtils
                                  .buildTypeFromClass(source)
                                  .findPropertySignature(propertyName)
                                ?: return@Pointer null
        Angular2SourceFieldDirectiveProperty(source, propertySignature, kind, name, required, isSignalProperty, declarationSource)
      }
    }

    override fun equals(other: Any?): Boolean =
      other === this ||
      other is Angular2SourceFieldDirectiveProperty
      && super.equals(other)

  }

  private class Angular2SourceMappedDirectiveProperty(
    owner: TypeScriptClass,
    signature: JSRecordType.PropertySignature,
    kind: PolySymbolKind,
    name: String,
    required: Boolean,
    isSignalProperty: Boolean,
    declarationSource: PsiElement?,
    override val sourceElement: PsiElement,
    override val textRangeInSourceElement: TextRange,
  ) : Angular2SourceDirectiveProperty(owner, signature, kind, name, required, isSignalProperty, declarationSource),
      PolySymbolDeclaredInPsi {

    override fun createPointer(): Pointer<Angular2SourceMappedDirectiveProperty> {
      val ownerPtr = owner.createSmartPointer()
      val sourceElementPtr = sourceElement.createSmartPointer()
      val propertyName = signature.memberName
      val name = name
      val kind = this@Angular2SourceMappedDirectiveProperty.kind
      val required = required
      val isSignalProperty = isSignalProperty
      val declarationSourcePtr = declarationSource?.createSmartPointer()
      val textRangeInSourceElement = textRangeInSourceElement
      return Pointer {
        val owner = ownerPtr.dereference()
                    ?: return@Pointer null
        val sourceElement = sourceElementPtr.dereference()
                            ?: return@Pointer null
        val declarationSource = declarationSourcePtr?.let { it.dereference() ?: return@Pointer null }
        val propertySignature = Angular2TypeUtils
                                  .buildTypeFromClass(owner)
                                  .findPropertySignature(propertyName)
                                ?: return@Pointer null
        Angular2SourceMappedDirectiveProperty(owner, propertySignature, kind, name, required, isSignalProperty,
                                              declarationSource, sourceElement, textRangeInSourceElement)
      }
    }

    override fun equals(other: Any?): Boolean =
      other === this ||
      other is Angular2SourceMappedDirectiveProperty
      && super.equals(other)
      && other.sourceElement == sourceElement
      && other.textRangeInSourceElement == textRangeInSourceElement


    override fun hashCode(): Int {
      var result = super.hashCode()
      result = 31 * result + sourceElement.hashCode()
      result = 31 * result + textRangeInSourceElement.hashCode()
      return result
    }

  }

}
