// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.refactoring

import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.lang.javascript.refactoring.JSRenameExtension
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.angular2.Angular2DecoratorUtil.findDecorator
import org.angular2.naming.Angular2EntityKind

/**
 * Renames the files of an Angular class together with the file of the class.
 * A component has a template, a stylesheet and a test file. Each other kind has only a test file.
 * A related file has the name of the class file with another extension, like `user-profile.html` for `user-profile.ts`.
 */
class Angular2RenameExtension : JSRenameExtension {
  override fun getAdditionalFilesToRename(original: PsiElement,
                                          originalFile: PsiFile,
                                          newFileName: String): Map<PsiFile, String> {
    if (original !is JSClass) return emptyMap()
    val kind = Angular2EntityKind.of(original)
                 ?.takeIf { findDecorator(original, it.decorator) != null }
               ?: return emptyMap()
    val dir = originalFile.containingDirectory ?: return emptyMap()
    val oldFileName = originalFile.virtualFile?.nameWithoutExtension ?: return emptyMap()
    val extensions = if (kind == Angular2EntityKind.COMPONENT) COMPONENT_EXTENSIONS else TEST_EXTENSIONS
    return extensions.mapNotNull { extension ->
      dir.findFile("$oldFileName.$extension")?.let { it to "$newFileName.$extension" }
    }.toMap()
  }

  private val TEST_EXTENSIONS = listOf("spec.ts")

  private val COMPONENT_EXTENSIONS = listOf("css", "scss", "sass", "less", "styl", "html", "ng.html") + TEST_EXTENSIONS

}
