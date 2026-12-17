// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.naming

import com.intellij.lang.javascript.names.JSNamesSuggester
import com.intellij.lang.javascript.psi.JSNamedElement
import com.intellij.lang.javascript.psi.ecmal4.JSClass

/**
 * Suggests the file name of an Angular class by the [Angular2FileNameConvention] of the class.
 */
class Angular2NamesSuggester : JSNamesSuggester {
  override fun suggestFileName(namedElement: JSNamedElement, newElementName: String): String? {
    if (namedElement !is JSClass) return null
    val kind = Angular2EntityKind.of(namedElement) ?: return null
    return Angular2FileNameConvention.of(namedElement, kind)?.fileName(newElementName)
  }
}
