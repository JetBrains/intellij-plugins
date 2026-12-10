// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang

import com.intellij.javascript.web.js.WebJSTypesUtil
import com.intellij.lang.javascript.evaluation.JSExpressionTypeFactory
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider.withTypeEvaluationLocation
import com.intellij.lang.javascript.psi.JSCallItem
import com.intellij.lang.javascript.psi.JSExpression
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.JSVariable
import com.intellij.lang.javascript.psi.resolve.generic.JSTypeSubstitutorImpl
import com.intellij.lang.javascript.psi.stubs.JSImplicitElement
import com.intellij.lang.javascript.psi.types.JSArrayTypeImpl
import com.intellij.lang.javascript.psi.types.JSBooleanLiteralTypeImpl
import com.intellij.lang.javascript.psi.types.JSCompositeTypeFactory
import com.intellij.lang.javascript.psi.types.JSFunctionTypeImpl
import com.intellij.lang.javascript.psi.types.JSParameterTypeDecoratorImpl
import com.intellij.lang.javascript.psi.types.JSRecordTypeImpl
import com.intellij.lang.javascript.psi.types.JSTypeSource
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory
import com.intellij.lang.javascript.psi.types.JSTypeSubstitutor
import com.intellij.lang.javascript.psi.types.JSUnknownType
import com.intellij.lang.javascript.psi.types.TypeScriptJSFunctionTypeImpl
import com.intellij.lang.javascript.psi.types.guard.TypeScriptTypeRelations
import com.intellij.lang.javascript.psi.types.recordImpl.CallSignatureImpl
import com.intellij.lang.javascript.psi.types.recordImpl.PropertySignatureImpl
import com.intellij.lang.typescript.resolve.TypeScriptGenericTypesEvaluator
import com.intellij.polySymbols.html.attributes.HtmlAttributeSymbolDescriptor
import com.intellij.polySymbols.html.elements.HtmlElementSymbolDescriptor
import com.intellij.polySymbols.js.jsType
import com.intellij.polySymbols.utils.unwrapMatchedSymbols
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.xml.XmlTag
import com.intellij.util.asSafely
import org.jetbrains.vuejs.codeInsight.findJSExpression
import org.jetbrains.vuejs.codeInsight.resolveLocalComponent
import org.jetbrains.vuejs.editor.VueInjector
import org.jetbrains.vuejs.index.processScriptSetupTopLevelDeclarations
import org.jetbrains.vuejs.lang.html.psi.VueRefAttribute
import org.jetbrains.vuejs.model.VueComponent
import org.jetbrains.vuejs.model.VueModelManager
import org.jetbrains.vuejs.model.source.VueCompositionInfoHelper
import org.jetbrains.vuejs.model.tryResolveSrcReference

/**
 * Resolves the Vue PSI through the Vue model.
 */
internal class VueBackendPsiResolveSupport : VuePsiResolveSupport {
  override fun resolveScriptSrcReference(tag: XmlTag): PsiElement? =
    tag.tryResolveSrcReference()

  override fun buildScriptSetupModuleType(module: PsiElement): JSType? =
    CachedValuesManager.getCachedValue(module) {
      val returnType = VueModelManager.findEnclosingContainer(module).thisType.asRecordType()
      val returnTypeInstantiated = returnType.transformTypeHierarchy(TypeScriptTypeRelations.instantiationTransformer(false))
      val source = JSTypeSourceFactory.createTypeSource(module, true)
      val functionType = TypeScriptJSFunctionTypeImpl(source, emptyList(), emptyList(), null, returnTypeInstantiated)
      val defaultProperty = PropertySignatureImpl("default", null, true, true, module)
      val recordType = JSRecordTypeImpl(source, listOf(CallSignatureImpl(true, functionType), defaultProperty))
      CachedValueProvider.Result.createSingleDependency(recordType, PsiModificationTracker.MODIFICATION_COUNT)
    }

  override fun findScriptSetupRefElement(attribute: VueRefAttribute, name: String): JSImplicitElement? {
    var result: JSVariable? = null
    processScriptSetupTopLevelDeclarations(attribute) { resolved ->
      if (resolved is JSVariable && resolved.name == name) {
        result = resolved
        false
      }
      else true
    }
    return result?.let { VueCompositionInfoHelper.getUnwrappedRefElement(it, attribute) }
  }

  override fun resolveRefTagType(attribute: VueRefAttribute): JSType? {
    val component = VueModelManager.findEnclosingContainer(attribute) as? VueComponent ?: return null
    val source = JSTypeSourceFactory.createTypeSource(attribute, true)
    val tagName = attribute.containingTagName
    return (resolveLocalComponent(component, tagName, attribute.containingFile.originalFile)
              .takeIf { it.isNotEmpty() }
              ?.map { it.thisType }
              ?.let { JSCompositeTypeFactory.createUnionType(source, it) }
            ?: withTypeEvaluationLocation(attribute) { WebJSTypesUtil.getHtmlElementClassType(source, tagName) })
      .let { if (attribute.isList) JSArrayTypeImpl(it, it.source) else it }
  }

  override fun getTypeSubstitutorForGenerics(tag: XmlTag): JSTypeSubstitutor =
    getVueTypeSubstitutorForGenerics(tag)

  override fun getSlotTypeFromContext(context: PsiElement): JSType? =
    org.jetbrains.vuejs.model.getSlotTypeFromContext(context)

  override fun getInterpolationDelimiters(context: PsiElement): com.intellij.openapi.util.Pair<String, String>? =
    VueInjector.Holder.BRACES_FACTORY.`fun`(context)
}

fun getVueTypeSubstitutorForGenerics(tag: XmlTag): JSTypeSubstitutor {
  val pairs = tag.attributes.mapNotNull { attr ->
    val value = attr.valueElement
    val expression = if (value != null)
      value.findJSExpression<JSExpression>()
      ?: return@mapNotNull null
    else
      null

    val expectedType =
      attr.descriptor
        ?.asSafely<HtmlAttributeSymbolDescriptor>()
        ?.symbol
        ?.jsType
    if (expectedType != null)
      Pair(expectedType, expression)
    else
      null
  }

  val substitutor = TypeScriptGenericTypesEvaluator.getInstance().getTypeSubstitutorForCallItem(
    JSFunctionTypeImpl(
      JSTypeSource.EMPTY_TS,
      pairs.map { (paramType, _) -> JSParameterTypeDecoratorImpl(paramType, false, false, true) },
      null
    ),
    object : JSCallItem {
      override fun getArgumentTypes(argumentTypeFactory: JSExpressionTypeFactory): List<JSType?> =
        pairs.map { (_, expression) ->
          if (expression == null) JSBooleanLiteralTypeImpl(true, false, JSTypeSource.EMPTY_TS)
          else argumentTypeFactory.evaluate(expression)
        }

      override fun getArgumentSize(): Int = pairs.size

      override fun getPsiContext(): PsiElement =
        tag
    }, null
  ) as JSTypeSubstitutorImpl
  val component = (tag.descriptor as? HtmlElementSymbolDescriptor)
    ?.symbol
    ?.unwrapMatchedSymbols()
    ?.firstNotNullOfOrNull { it as? VueComponent }
  component?.typeParameters?.forEach {
    if (!substitutor.containsId(it.genericId)) {
      substitutor.put(it.genericId, JSUnknownType.TS_INSTANCE)
    }
  }
  return substitutor
}
