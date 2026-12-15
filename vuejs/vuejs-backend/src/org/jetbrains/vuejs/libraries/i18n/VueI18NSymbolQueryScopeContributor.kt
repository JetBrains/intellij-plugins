// Copyright 2000-2021 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs.libraries.i18n

import com.intellij.lang.Language
import com.intellij.model.Pointer
import com.intellij.patterns.PlatformPatterns
import com.intellij.patterns.PlatformPatterns.psiFile
import com.intellij.patterns.StandardPatterns.instanceOf
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbol.InjectLanguageProperty
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.framework.framework
import com.intellij.polySymbols.html.HTML_ELEMENTS
import com.intellij.polySymbols.query.PolySymbolListSymbolsQueryParams
import com.intellij.polySymbols.query.PolySymbolQueryScopeContributor
import com.intellij.polySymbols.query.PolySymbolQueryScopeProviderRegistrar
import com.intellij.polySymbols.query.PolySymbolQueryStack
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.psi.createSmartPointer
import com.intellij.psi.html.HtmlTag
import com.intellij.psi.impl.source.xml.XmlTextImpl
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.xml.util.HtmlUtil.LANG_ATTRIBUTE_NAME
import org.jetbrains.vuejs.lang.html.VueFileType
import org.jetbrains.vuejs.model.VueSymbol
import org.jetbrains.vuejs.web.VUE_TOP_LEVEL_ELEMENTS
import org.jetbrains.vuejs.web.VueFramework

class VueI18NSymbolQueryScopeContributor : PolySymbolQueryScopeContributor {

  override fun registerProviders(registrar: PolySymbolQueryScopeProviderRegistrar) {
    registrar
      .forAnywhere()
      .inContext { it.framework == VueFramework.ID }
      .contributeScopeProvider { _, location ->
        if (location != null && PolyContext.getPackageVersion(VUE_I18N_PACKAGE, location) != null)
          listOf(VUE_I18N_SCOPE)
        else
          emptyList()
      }

    registrar
      .inContext { it.framework == VueFramework.ID }
      .inFile(psiFile().withFileType(instanceOf(VueFileType::class.java)))
      .forPsiLocation(PlatformPatterns.psiElement(HtmlTag::class.java))
      .contributeScopeProvider { location ->
        if (location.name == "i18n" && location.parentTag == null)
          listOf(I18nTagInjectionKind(location))
        else
          emptyList()
      }
  }

  private class I18nTagInjectionKind(private val tag: HtmlTag) : PolySymbolScope {
    override fun equals(other: Any?): Boolean =
      other is I18nTagInjectionKind
      && other.tag == tag

    override fun hashCode(): Int =
      tag.hashCode()

    override fun createPointer(): Pointer<I18nTagInjectionKind> {
      val tag = this.tag.createSmartPointer()
      return Pointer {
        tag.dereference()?.let { I18nTagInjectionKind(it) }
      }
    }

    override fun getSymbols(
      kind: PolySymbolKind,
      params: PolySymbolListSymbolsQueryParams,
      stack: PolySymbolQueryStack,
    ): List<PolySymbol> {
      if (kind == VUE_TOP_LEVEL_ELEMENTS) {
        val language = tag.getAttributeValue(LANG_ATTRIBUTE_NAME)
                         ?.let { lang -> Language.getRegisteredLanguages().find { it.id.equals(lang, true) } }
                       ?: if (PsiTreeUtil.getChildOfType(tag, XmlTextImpl::class.java)
                           ?.chars?.find { !it.isWhitespace() }?.let { it == '{' || it == '[' } != false)
                         Language.findLanguageByID("JSON")
                       else
                         Language.findLanguageByID("yaml")
        return language?.id?.let { listOf(I18nTagExtension(it)) } ?: emptyList()
      }
      else return emptyList()
    }
  }

  private class I18nTagExtension(private val lang: String) : VueSymbol {

    override val name: String
      get() = "i18n"

    override val kind: PolySymbolKind
      get() = HTML_ELEMENTS

    override val extension: Boolean
      get() = true

    @PolySymbol.Property(InjectLanguageProperty::class)
    val injectLanguage: String
      get() = lang

    override fun createPointer(): Pointer<out PolySymbol> =
      Pointer.hardPointer(this)
  }

}