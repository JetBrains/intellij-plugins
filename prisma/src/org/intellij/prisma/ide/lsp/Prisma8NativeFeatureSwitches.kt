// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.lsp

import com.intellij.codeInsight.TargetElementEvaluatorEx2
import com.intellij.codeInsight.highlighting.HighlightErrorFilter
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiReference

/**
 * Hides the declarations of a contract from the platform while the Prisma 8 language server supplies navigation.
 * Without a declaration under the caret, go to definition, find usages, and rename have only the server as their source.
 * The references are hidden in `PrismaReferenceElementBase`.
 */
class PrismaTargetElementEvaluator : TargetElementEvaluatorEx2() {
  override fun isAcceptableNamedParent(parent: PsiElement): Boolean =
    parent.containingFile?.isServedByPrisma8Server(Prisma8ServerFeature.NAVIGATION) != true

  override fun getElementByReference(ref: PsiReference, flags: Int): PsiElement? = null
}

/**
 * Hides the native parser errors of a contract while the Prisma 8 language server reports its errors.
 * The server reports each syntax error too, and it is the same parser that `prisma contract emit` uses.
 */
class PrismaHighlightErrorFilter : HighlightErrorFilter() {
  override fun shouldHighlightErrorElement(element: PsiErrorElement): Boolean =
    element.containingFile?.isServedByPrisma8Server(Prisma8ServerFeature.DIAGNOSTICS) != true
}
