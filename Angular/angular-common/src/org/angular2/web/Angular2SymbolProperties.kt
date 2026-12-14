// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.web

import com.intellij.polySymbols.PolySymbolProperty

/** Marks a symbol of an Angular binding pattern, such as `[property]` or `(event)`. */
object Angular2BindingPatternProperty : PolySymbolProperty<Boolean>("ng-binding-pattern", Boolean::class.java)

/** Marks a symbol that matches a name, which Angular does not know, so that an inspection can report the name. */
object Angular2ErrorSymbolProperty : PolySymbolProperty<Boolean>("ng-error-symbol", Boolean::class.java)

/** The value `false` tells that a host binding cannot use the attribute. */
object Angular2HostBindingProperty : PolySymbolProperty<Boolean>("ng-host-binding", Boolean::class.java)
