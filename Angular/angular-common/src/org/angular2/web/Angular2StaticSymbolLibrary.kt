// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.polySymbols.PolySymbolProperty
import com.intellij.polySymbols.context.PolyContextPackage
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolBuilder
import com.intellij.polySymbols.web.staticSymbols.StaticWebSymbolLibrary
import icons.AngularIcons
import org.angular2.lang.Angular2LangUtil

/**
 * The libraries that define the static Angular symbols, as the names of the web-types files did before.
 * The documentation of a symbol shows the library.
 */
internal object Angular2StaticSymbolLibrary {
  val ANGULAR_CORE: StaticWebSymbolLibrary = angularLibrary(Angular2LangUtil.ANGULAR_CORE_PACKAGE, Angular2LangUtil.ANGULAR_CORE)
  val ANGULAR: StaticWebSymbolLibrary = angularLibrary("@angular", null)
  val ANGULAR_HACKS: StaticWebSymbolLibrary = angularLibrary("angular-hacks", null, hasIcon = false)
  val HAMMERJS: StaticWebSymbolLibrary = angularLibrary("hammerjs", null, hasIcon = false)
  val IONIC_ANGULAR: StaticWebSymbolLibrary = angularLibrary(Angular2LangUtil.IONIC_ANGULAR_PACKAGE, Angular2LangUtil.IONIC_ANGULAR)
}

private fun angularLibrary(
  name: String,
  versionPackage: PolyContextPackage<*>?,
  hasIcon: Boolean = true,
): StaticWebSymbolLibrary =
  StaticWebSymbolLibrary(
    name = name,
    bundle = Angular2SymbolsDocBundle.bundle,
    framework = Angular2LangUtil.ANGULAR_FRAMEWORK_ID,
    icon = if (hasIcon) AngularIcons.Angular2 else null,
    docHideIcon = true,
    versionPackage = versionPackage,
    typeSupport = { Angular2StaticSymbolTypeSupport.getInstance().typeSupport },
  )

/** Sets [Angular2BindingPatternProperty]. */
internal fun StaticWebSymbolBuilder.bindingPattern() {
  property(Angular2BindingPatternProperty, true)
}

/** Sets [Angular2ErrorSymbolProperty]. */
internal fun StaticWebSymbolBuilder.errorSymbol() {
  property(Angular2ErrorSymbolProperty, true)
}

/** Sets [Angular2HostBindingProperty] to `false`. */
internal fun StaticWebSymbolBuilder.noHostBinding() {
  property(Angular2HostBindingProperty, false)
}

/** Sets the module that must declare the function of an implicit field usage. The JS support of the platform reads it. */
internal fun StaticWebSymbolBuilder.importModule(module: String) {
  property(IMPORT_PROPERTY, module)
}

private val IMPORT_PROPERTY: PolySymbolProperty<String> = PolySymbolProperty["import"]
