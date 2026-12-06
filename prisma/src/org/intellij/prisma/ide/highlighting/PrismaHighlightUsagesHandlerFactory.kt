// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.highlighting

import com.intellij.codeInsight.highlighting.HighlightUsagesHandlerBase
import com.intellij.codeInsight.highlighting.HighlightUsagesHandlerFactoryBase
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.SyntaxTraverser
import com.intellij.psi.util.parentOfType
import com.intellij.util.Consumer
import org.intellij.prisma.ide.lsp.Prisma8ServerFeature
import org.intellij.prisma.ide.lsp.isServedByPrisma8Server
import org.intellij.prisma.lang.psi.PrismaReferenceElement

/**
 * Highlights the usages of the declaration under the caret in a contract whose navigation comes from the Prisma 8 language server.
 * The platform cannot do it there: the native declarations and references are hidden from it, and the server has no document highlights.
 * Highlighting stays native, so this handler finds the usages with the native resolve.
 */
class PrismaHighlightUsagesHandlerFactory : HighlightUsagesHandlerFactoryBase() {
  override fun createHighlightUsagesHandler(editor: Editor, psiFile: PsiFile, target: PsiElement): HighlightUsagesHandlerBase<PsiElement>? {
    if (!psiFile.isServedByPrisma8Server(Prisma8ServerFeature.NAVIGATION)) return null
    val declaration = findDeclaration(target) ?: return null
    return PrismaHighlightUsagesHandler(editor, psiFile, declaration)
  }

  /**
   * [leaf] is the name of a declaration, or the name of a reference to one.
   */
  private fun findDeclaration(leaf: PsiElement): PsiNameIdentifierOwner? {
    val declaration = leaf.parent as? PsiNameIdentifierOwner
    if (declaration != null && declaration.nameIdentifier == leaf) return declaration

    val reference = leaf.parentOfType<PrismaReferenceElement>(withSelf = true) ?: return null
    if (reference.referenceNameElement != leaf) return null
    return reference.resolve() as? PsiNameIdentifierOwner
  }
}

private class PrismaHighlightUsagesHandler(editor: Editor, file: PsiFile, private val declaration: PsiNameIdentifierOwner)
  : HighlightUsagesHandlerBase<PsiElement>(editor, file) {

  override fun getTargets(): List<PsiElement> = listOf(declaration)

  override fun selectTargets(targets: List<PsiElement>, selectionConsumer: Consumer<in List<PsiElement>>) {
    selectionConsumer.consume(targets)
  }

  override fun computeUsages(targets: List<PsiElement>) {
    val name = declaration.name ?: return
    val nameIdentifier = declaration.nameIdentifier
    if (nameIdentifier != null && nameIdentifier.containingFile == myFile) myWriteUsages.add(nameIdentifier.textRange)

    for (reference in SyntaxTraverser.psiTraverser(myFile).filter(PrismaReferenceElement::class.java)) {
      if (reference.referenceName != name || reference.resolve() != declaration) continue
      reference.referenceNameElement?.let { myReadUsages.add(it.textRange) }
    }
  }

  // The usages of this handler are the whole result. The platform search finds nothing in such a file.
  override fun highlightReferences(): Boolean = false
}
