// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.markdown.utils.doc.DocMarkdownToHtmlConverter
import com.intellij.model.Pointer
import com.intellij.openapi.project.DefaultProjectFactory
import com.intellij.platform.backend.documentation.DocumentationTarget
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbol.DocHideIconProperty
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.documentation.PolySymbolDocumentationTarget
import com.intellij.polySymbols.framework.FrameworkId
import com.intellij.polySymbols.html.HtmlFrameworkSymbol
import com.intellij.psi.PsiElement
import icons.AngularIcons
import org.angular2.lang.Angular2LangUtil
import org.jetbrains.annotations.ApiStatus
import javax.swing.Icon

/**
 * A static Angular symbol: a symbol that the Angular plugin defines in code, not in the project code or in a web-types file.
 *
 * A static symbol is immutable and is not bound to a project, so all projects share it.
 * The symbol keeps only the key of its description in [Angular2SymbolsDocBundle].
 * The documentation loads the description and renders it from Markdown, as the web-types files do.
 */
@ApiStatus.Internal
abstract class Angular2StaticSymbol internal constructor(
  internal val descriptionKey: String?,
  internal val docUrl: String?,
) : HtmlFrameworkSymbol {

  override val framework: FrameworkId
    get() = Angular2LangUtil.ANGULAR_FRAMEWORK_ID

  override val icon: Icon
    get() = AngularIcons.Angular2

  @PolySymbol.Property(DocHideIconProperty::class)
  private val docHideIcon: Boolean
    get() = true

  override fun createPointer(): Pointer<out Angular2StaticSymbol> =
    Pointer.hardPointer(this)

  override fun getDocumentationTarget(location: PsiElement?): DocumentationTarget =
    PolySymbolDocumentationTarget.create(this, location) { symbol, location ->
      description(symbol.descriptionKey?.let { key ->
        val project = location?.project ?: DefaultProjectFactory.getInstance().defaultProject
        DocMarkdownToHtmlConverter.convert(project, Angular2SymbolsDocBundle.message(key))
      })
      docUrl(symbol.docUrl)
      val version = location?.let { PolyContext.getPackageVersion(Angular2LangUtil.ANGULAR_CORE, it) }
      library(Angular2LangUtil.ANGULAR_CORE_PACKAGE + (version?.takeIf { it.isInstalled }?.let { "@" + it.rawVersion } ?: ""))
    }

  override fun toString(): String =
    "$kind/$name"
}
