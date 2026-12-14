// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.javascript.web.common.NodePackageVersion
import com.intellij.markdown.utils.doc.DocMarkdownToHtmlConverter
import com.intellij.model.Pointer
import com.intellij.openapi.project.DefaultProjectFactory
import com.intellij.openapi.util.text.StringUtil
import com.intellij.platform.backend.documentation.DocumentationTarget
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbol.DocHideIconProperty
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.context.PolyContextPackage
import com.intellij.polySymbols.documentation.PolySymbolDocumentationTarget
import com.intellij.polySymbols.framework.FrameworkId
import com.intellij.polySymbols.html.HtmlFrameworkSymbol
import com.intellij.psi.PsiElement
import icons.AngularIcons
import org.angular2.lang.Angular2LangUtil
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.annotations.Nls
import javax.swing.Icon

/**
 * A static Angular symbol: a symbol that the Angular plugin defines in code, not in the project code or in a web-types file.
 *
 * A static symbol is immutable and is not bound to a project, so all projects share it.
 * The symbol keeps only the key of its description in [Angular2SymbolsDocBundle].
 * The documentation loads the description and renders it as the [library] tells, as the web-types files do.
 */
@ApiStatus.Internal
abstract class Angular2StaticSymbol internal constructor(
  internal val descriptionKey: String?,
  internal val docUrl: String?,
) : HtmlFrameworkSymbol {

  /** The library that defines the symbol. */
  internal open val library: Angular2StaticSymbolLibrary
    get() = Angular2StaticSymbolLibrary.ANGULAR_CORE

  override val framework: FrameworkId
    get() = Angular2LangUtil.ANGULAR_FRAMEWORK_ID

  override val icon: Icon?
    get() = if (library.hasIcon) AngularIcons.Angular2 else null

  @PolySymbol.Property(DocHideIconProperty::class)
  private val docHideIcon: Boolean
    get() = true

  override fun createPointer(): Pointer<out Angular2StaticSymbol> =
    Pointer.hardPointer(this)

  override fun getDocumentationTarget(location: PsiElement?): DocumentationTarget =
    PolySymbolDocumentationTarget.create(this, location) { symbol, location ->
      val library = symbol.library
      description(symbol.descriptionKey?.let { key ->
        val text = Angular2SymbolsDocBundle.message(key)
        if (library.isMarkdown) {
          val project = location?.project ?: DefaultProjectFactory.getInstance().defaultProject
          DocMarkdownToHtmlConverter.convert(project, text)
        }
        else {
          plainTextToHtml(text)
        }
      })
      docUrl(symbol.docUrl)
      val version = library.versionPackage?.let { pkg -> location?.let { PolyContext.getPackageVersion(pkg, it) } }
      library(library.libraryName + (version?.takeIf { it.isInstalled }?.let { "@" + it.rawVersion } ?: ""))
    }

  override fun toString(): String =
    "$kind/$name"
}

/**
 * The library that defines a static Angular symbol, as the name of a web-types file did before.
 * The documentation of a symbol shows the library, and the library tells how to render the description.
 */
internal enum class Angular2StaticSymbolLibrary(
  /** The name of the library in the documentation. */
  val libraryName: String,
  /** The package that gives the version of the library in the documentation, if the package is installed. */
  val versionPackage: PolyContextPackage<NodePackageVersion>?,
  /** True if the description uses the Markdown syntax, and false if it is plain text. */
  val isMarkdown: Boolean,
  /** True if the symbol shows the Angular icon. */
  val hasIcon: Boolean,
) {
  ANGULAR_CORE(Angular2LangUtil.ANGULAR_CORE_PACKAGE, Angular2LangUtil.ANGULAR_CORE, isMarkdown = true, hasIcon = true),
  ANGULAR("@angular", null, isMarkdown = true, hasIcon = true),
  ANGULAR_HACKS("angular-hacks", null, isMarkdown = false, hasIcon = false),
  HAMMERJS("hammerjs", null, isMarkdown = false, hasIcon = false),
  IONIC_ANGULAR(Angular2LangUtil.IONIC_ANGULAR_PACKAGE, Angular2LangUtil.IONIC_ANGULAR, isMarkdown = true, hasIcon = true),
}

/** Renders a plain-text description as the web-types files render it. */
@Suppress("HardCodedStringLiteral")
private fun plainTextToHtml(text: @Nls String): @Nls String =
  "<p>" + StringUtil.escapeXmlEntities(text).replace(EOL_PATTERN, "<br>")

private val EOL_PATTERN: Regex = Regex("\n|\r\n")
