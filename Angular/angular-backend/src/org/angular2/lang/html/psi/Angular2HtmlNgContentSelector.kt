// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.lang.html.psi

import com.intellij.model.psi.PsiExternalReferenceHost
import com.intellij.psi.PsiElement

interface Angular2HtmlNgContentSelector : PsiElement, PsiExternalReferenceHost {
  /**
   * The text of the `select` attribute value. The stub gives it when the AST is not loaded.
   */
  val selectorText: String?
}