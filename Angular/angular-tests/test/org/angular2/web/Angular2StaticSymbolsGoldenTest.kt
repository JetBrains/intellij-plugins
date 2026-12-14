// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.PolySymbolApiStatus
import com.intellij.polySymbols.PolySymbolKind
import com.intellij.polySymbols.PolySymbolProperty
import com.intellij.polySymbols.html.getHtmlAttributeValue
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.documentation.PolySymbolDocumentationTarget
import com.intellij.polySymbols.html.HTML_ELEMENTS
import com.intellij.polySymbols.html.HTML_ATTRIBUTES
import com.intellij.polySymbols.css.CSS_PSEUDO_ELEMENTS
import com.intellij.polySymbols.css.NAMESPACE_CSS
import com.intellij.polySymbols.js.NAMESPACE_JS
import com.intellij.polySymbols.js.JS_KEYWORDS
import com.intellij.polySymbols.js.JS_SYMBOLS
import com.intellij.polySymbols.js.JS_EVENTS
import com.intellij.polySymbols.query.PolySymbolQueryExecutor
import com.intellij.polySymbols.query.PolySymbolQueryExecutorFactory
import com.intellij.polySymbols.query.PolySymbolScope
import com.intellij.polySymbols.utils.PolySymbolDelegate
import com.intellij.polySymbols.query.PolySymbolWithPattern
import com.intellij.polySymbols.utils.PolySymbolTypeSupport.TypeSupportProperty
import com.intellij.polySymbols.webTypes.WebTypesSymbol
import com.intellij.psi.PsiManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.asSafely
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TestUtil
import org.angular2.codeInsight.blocks.Angular2BlockParameterPrefixSymbol
import org.angular2.codeInsight.blocks.Angular2BlockParameterSymbol
import org.angular2.codeInsight.blocks.Angular2HtmlBlockSymbol
import org.angular2.codeInsight.blocks.PROP_IS_PRIMARY
import org.angular2.codeInsight.blocks.PROP_NESTED_SECONDARY_BLOCKS
import org.angular2.codeInsight.blocks.PROP_NO_CONTENT
import org.angular2.codeInsight.blocks.PROP_ORDER
import org.angular2.codeInsight.blocks.PROP_PARAMETER
import org.angular2.codeInsight.blocks.PROP_PARAMETER_REQUIRED
import org.angular2.codeInsight.blocks.PROP_PRIMARY_BLOCK
import org.angular2.codeInsight.blocks.PROP_UNIQUE
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.file.Files
import java.nio.file.Path

/**
 * Compares the static Angular symbols of each Angular version with a golden file.
 *
 * The golden files hold the symbols of the embedded Angular web-types files.
 * A change of the source of the static symbols must keep them, so the test protects the migration to Kotlin-built scopes.
 * Only [isStaticSymbol] knows the source of the symbols.
 * A missing golden file is written from the actual result, and the test fails.
 */
@TestApplication
class Angular2StaticSymbolsGoldenTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  /** Each version that changes the blocks, and the last version without blocks. */
  @ParameterizedTest
  @ValueSource(strings = ["16.2.0", "17.0.0", "18.0.0", "18.1.0", "19.0.0", "20.2.0", "21.2.0", "22.0.0"])
  fun blocks(version: String): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("package.json", """{ "dependencies": { "@angular/core": "$version" } }""")
    myFixture.addFileToProject("node_modules/@angular/core/package.json", """{ "name": "@angular/core", "version": "$version" }""")
    checkBlocks("blocks-$version.txt")
  }

  /** Without `@angular/core`, the template syntax context of a `.ws-context` file selects the blocks. */
  @Test
  fun `blocks of the template syntax context`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("package.json", "{}")
    myFixture.addFileToProject(PolyContext.POLY_SYMBOLS_CONTEXT_FILE, """{ "framework": "angular", "angular-template-syntax": "V_18_1" }""")
    checkBlocks("blocks-18.1.0.txt")
  }

  /** Each version that changes the static symbols other than the blocks. */
  @ParameterizedTest
  @ValueSource(strings = ["2.0.0", "10.0.0", "16.0.0", "17.0.0", "18.0.0", "18.1.0", "19.0.0", "20.2.0", "21.2.0", "22.0.0"])
  fun symbols(version: String): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("package.json", """{ "dependencies": { "@angular/core": "$version" } }""")
    myFixture.addFileToProject("node_modules/@angular/core/package.json", """{ "name": "@angular/core", "version": "$version" }""")
    checkSymbols("symbols-$version.txt")
  }

  @Test
  fun `symbols without angular core`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("package.json", "{}")
    myFixture.addFileToProject(PolyContext.POLY_SYMBOLS_CONTEXT_FILE, """{ "framework": "angular" }""")
    checkSymbols("symbols-no-package.txt")
  }

  @Test
  fun `symbols with ionic`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("package.json", """{ "dependencies": { "@angular/core": "22.0.0", "@ionic/angular": "8.0.0" } }""")
    myFixture.addFileToProject("node_modules/@angular/core/package.json", """{ "name": "@angular/core", "version": "22.0.0" }""")
    myFixture.addFileToProject("node_modules/@ionic/angular/package.json", """{ "name": "@ionic/angular", "version": "8.0.0" }""")
    checkSymbols("symbols-ionic.txt")
  }

  private suspend fun checkBlocks(goldenFile: String) {
    check(goldenFile) { executor ->
      val blocks = executor
        .listSymbolsQuery(NG_BLOCKS, false).run()
        .filter { isStaticSymbol(it) }
        .sortedBy { it.name }
      buildString {
        for (block in blocks) printBlock(executor, block)
      }
    }
  }

  /**
   * Prints the static symbols of each kind in [SYMBOL_KINDS], and the static symbols that each of them holds.
   * A held symbol of a kind is a symbol that a query with the holder as an additional scope gives, and a query without it does not.
   */
  private suspend fun checkSymbols(goldenFile: String) {
    check(goldenFile) { executor ->
      buildString {
        for (kind in SYMBOL_KINDS) {
          val symbols = staticSymbols(executor, kind, null)
          if (symbols.isEmpty()) continue
          append("== ").append(kind).append("\n")
          for (symbol in symbols) printHolder(executor, 0, symbol)
        }
      }
    }
  }

  private fun StringBuilder.printHolder(executor: PolySymbolQueryExecutor, level: Int, symbol: PolySymbol) {
    printSymbol(level, "", symbol)
    if (level >= MAX_NESTING || symbol !is PolySymbolScope) return
    for (kind in NESTED_KINDS) {
      val outer = staticSymbols(executor, kind, null).map { it.name }.toSet()
      val nested = staticSymbols(executor, kind, symbol).filter { it.name !in outer }
      printList(level + 1, kind.toString(), nested) { nestedLevel, it -> printHolder(executor, nestedLevel, it) }
    }
  }

  private fun staticSymbols(executor: PolySymbolQueryExecutor, kind: PolySymbolKind, holder: PolySymbolScope?): List<PolySymbol> =
    executor.listSymbolsQuery(kind, false)
      .apply { if (holder != null) additionalScope(holder) }
      .run()
      .filter { isStaticSymbol(it) }
      .sortedWith(compareBy({ it.name }, { it.priority?.value ?: 0.0 }))

  private suspend fun check(goldenFile: String, dump: (PolySymbolQueryExecutor) -> String) {
    myFixture.addFileToProject(TEMPLATE, "")
    withContext(Dispatchers.EDT) {
      UIUtil.dispatchAllInvocationEvents()
    }
    // The fixture refreshes the file system with a write action, so find the file before the read action.
    val virtualFile = myFixture.tempDirFixture.getFile(TEMPLATE)!!
    val actual = readAction {
      val file = PsiManager.getInstance(myFixture.project).findFile(virtualFile)!!
      dump(PolySymbolQueryExecutorFactory.create(file, false))
    }
    checkGolden(goldenFile, actual)
  }

  /**
   * Gives true if [symbol] is a static Angular symbol.
   * Now the Kotlin-built [Angular2StaticSymbol]s and the embedded Angular web-types files hold the static Angular symbols.
   */
  private fun isStaticSymbol(symbol: PolySymbol): Boolean =
    when (symbol) {
      is PolySymbolDelegate<*> -> isStaticSymbol(symbol.delegate)
      is Angular2StaticSymbol -> true
      else -> symbol.asSafely<WebTypesSymbol>()?.origin?.framework == "angular"
    }

  private fun StringBuilder.printBlock(executor: PolySymbolQueryExecutor, block: PolySymbol) {
    printSymbol(0, "@", block)
    val blockSymbol = block as Angular2HtmlBlockSymbol
    printList(1, "parameters", blockSymbol.parameters) { level, it -> printParameter(executor, level, it) }
    printList(1, "prefixes", blockSymbol.parameterPrefixes) { level, it -> printPrefix(executor, level, it) }
    printList(1, "implicit variables", blockSymbol.implicitVariables.sortedBy { it.name }) { level, it -> printSymbol(level, "", it) }
  }

  private fun StringBuilder.printPrefix(executor: PolySymbolQueryExecutor, level: Int, prefix: Angular2BlockParameterPrefixSymbol) {
    printSymbol(level, "", prefix)
    printList(level + 1, "parameters", prefix.parameters) { nested, it -> printParameter(executor, nested, it) }
  }

  private fun StringBuilder.printParameter(executor: PolySymbolQueryExecutor, level: Int, parameter: Angular2BlockParameterSymbol) {
    printSymbol(level, "", parameter)
    printList(level + 1, "triggers", parameter.triggers.sortedBy { it.name }) { nested, it -> printSymbol(nested, "", it) }
    val jsSymbols = executor.listSymbolsQuery(JS_SYMBOLS, false).additionalScope(parameter).run()
      .filter { isStaticSymbol(it) }
      .sortedBy { it.name }
    printList(level + 1, "js symbols", jsSymbols) { nested, it -> printSymbol(nested, "", it) }
  }

  private fun <T> StringBuilder.printList(level: Int, title: String, items: List<T>, print: StringBuilder.(Int, T) -> Unit) {
    if (items.isEmpty()) return
    indent(level).append(title).append(":\n")
    for (item in items) print(level + 1, item)
  }

  private fun StringBuilder.printSymbol(level: Int, prefix: String, symbol: PolySymbol) {
    indent(level).append(prefix).append(symbol.name).append(" (").append(symbol.kind).append(")\n")
    val documentation = symbol.getDocumentationTarget(null).asSafely<PolySymbolDocumentationTarget>()?.documentation
    printProperty(level + 1, "description", documentation?.description?.replace("\n", "\\n"))
    printProperty(level + 1, "docUrl", documentation?.docUrl)
    printProperty(level + 1, "priority", symbol.priority?.takeIf { it != PolySymbol.Priority.NORMAL })
    printProperty(level + 1, "apiStatus", symbol.apiStatus.takeIf { it !is PolySymbolApiStatus.Stable || it.since != null }?.let(::apiStatusText))
    printProperty(level + 1, "modifiers", symbol.modifiers.map { it.name }.sorted().takeIf { it.isNotEmpty() })
    printProperty(level + 1, "pattern", if (symbol is PolySymbolWithPattern) symbol.pattern else null)
    printProperty(level + 1, "type", symbol[TypeSupportProperty]?.typeProperty?.let { symbol[it] })
    printProperty(level + 1, "extension", symbol.extension.takeIf { it })
    printProperty(level + 1, "attrValue", symbol.getHtmlAttributeValue(null)?.let {
      listOfNotNull(it.kind, it.type, it.required, it.default, it.langType).joinToString(", ")
    })
    printProperty(level + 1, "exclusiveFor", EXCLUSIVE_KINDS.filter { (symbol as? PolySymbolScope)?.isExclusiveFor(it) == true }
      .takeIf { it.isNotEmpty() })
    for (property in PROPERTIES) {
      printProperty(level + 1, property.name, symbol[property])
    }
  }

  private fun apiStatusText(status: PolySymbolApiStatus): String {
    val (name, message) = when (status) {
      is PolySymbolApiStatus.Deprecated -> "Deprecated" to status.message
      is PolySymbolApiStatus.Obsolete -> "Obsolete" to status.message
      is PolySymbolApiStatus.Experimental -> "Experimental" to status.message
      is PolySymbolApiStatus.Stable -> "Stable" to null
    }
    return "$name(message=$message, since=${status.since})"
  }

  private fun StringBuilder.printProperty(level: Int, name: String, value: Any?) {
    if (value == null) return
    indent(level).append(name).append(": ").append(value.toString().replace("\n", "\n" + "  ".repeat(level + 1))).append("\n")
  }

  private fun StringBuilder.indent(level: Int): StringBuilder =
    append("  ".repeat(level))

  private fun checkGolden(fileName: String, actual: String) {
    val file = Path.of(Angular2TestUtil.getBaseTestDataPath(), "staticSymbols", fileName)
    if (!Files.exists(file)) {
      Files.createDirectories(file.parent)
      Files.writeString(file, actual)
      fail<Unit>("The golden file $file did not exist. It is written now.")
    }
    assertEquals(Files.readString(file).replace("\r\n", "\n"), actual, fileName)
  }

  private companion object {
    const val TEMPLATE = "src/app.component.html"
    const val MAX_NESTING = 2

    val NG_CUSTOM_EVENTS: PolySymbolKind = PolySymbolKind[NAMESPACE_JS, "ng-custom-events"]
    val IMPLICIT_FIELD_USAGES: PolySymbolKind = PolySymbolKind[NAMESPACE_JS, "implicit-field-through-initializer-method-call-usages"]
    val CSS_CLASSES: PolySymbolKind = PolySymbolKind[NAMESPACE_CSS, "classes"]
    val NG_UNKNOWN_PROPERTY: PolySymbolKind = PolySymbolKind[NAMESPACE_JS, "ng-unknown-property"]
    val NG_KEY_NAMES: PolySymbolKind = PolySymbolKind[NAMESPACE_JS, "key-names"]

    val PROPERTIES: List<PolySymbolProperty<*>> = listOf(
      PROP_IS_PRIMARY, PROP_PRIMARY_BLOCK, PROP_UNIQUE, PROP_ORDER, PROP_NESTED_SECONDARY_BLOCKS, PROP_NO_CONTENT, PROP_PARAMETER,
      PROP_PARAMETER_REQUIRED, PolySymbol.HideFromCompletionProperty, PolySymbol.DocHidePatternProperty, Angular2BindingPatternProperty,
      Angular2ErrorSymbolProperty, Angular2HostBindingProperty,
    )

    val EXCLUSIVE_KINDS: List<PolySymbolKind> = listOf(JS_SYMBOLS, JS_KEYWORDS)

    /** The kinds of the static Angular symbols other than the blocks. */
    val SYMBOL_KINDS: List<PolySymbolKind> = listOf(
      HTML_ELEMENTS, HTML_ATTRIBUTES, JS_EVENTS, NG_PROPERTY_BINDINGS, NG_EVENT_BINDINGS, CSS_PSEUDO_ELEMENTS,
      NG_CUSTOM_EVENTS, NG_TEMPLATE_BINDING_KEYWORDS, NG_COMPONENT_LIFECYCLE_HOOKS, IMPLICIT_FIELD_USAGES,
      NG_DIRECTIVE_ONE_TIME_BINDINGS, NG_CUSTOM_PROPERTY,
    )

    /** The kinds of the static symbols that another static symbol holds. */
    val NESTED_KINDS: List<PolySymbolKind> = listOf(
      HTML_ATTRIBUTES, CSS_CLASSES, NG_UNKNOWN_PROPERTY, NG_DIRECTIVE_EXPORTS_AS, NG_DIRECTIVE_IN_OUTS, NG_STRUCTURAL_DIRECTIVES,
      NG_I18N_ATTRIBUTES, NG_KEY_EVENT_MODIFIERS, NG_KEY_NAMES,
    )
  }
}
