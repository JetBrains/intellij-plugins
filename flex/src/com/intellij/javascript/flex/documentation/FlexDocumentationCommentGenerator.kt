// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.documentation

import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil
import com.intellij.lang.javascript.documentation.JSDocumentationCommentGeneratorBase
import com.intellij.lang.javascript.psi.JSFunction
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner
import com.intellij.lang.javascript.psi.types.primitives.JSVoidType
import com.intellij.psi.PsiElement


class FlexDocumentationCommentGenerator : JSDocumentationCommentGeneratorBase() {

  override fun appendFunctionInfoDoc(function: JSFunction) {
    val type: JSType? = ActionScriptPsiImplUtil.getTypeFromDeclaration(function)

    if (type != null && (type !is JSVoidType) && !function.isGetProperty()) {
      append("* @return \n")
    }
  }

  /**
   * ActionScript declares the types in the code, so the stub has no `@type` tag.
   */
  override fun shouldAddTypeAnnotation(context: PsiElement?): Boolean = false

  /**
   * ActionScript declares the access modifiers in the code, so the stub has no access tag.
   */
  override fun getDeclarationAccessModifier(name: String?, attributeListOwner: JSAttributeListOwner?): JSAttributeList.AccessType? = null
}
