// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.refactoring

import com.intellij.lang.javascript.buildTools.npm.PackageJsonUtil
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.lang.javascript.refactoring.JSRenameExtension
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileSystemItem
import org.angular2.Angular2DecoratorUtil.findDecorator
import org.angular2.cli.config.AngularConfigProvider
import org.angular2.naming.Angular2EntityKind
import org.angular2.naming.Angular2FileNameConvention

/**
 * Renames the files of an Angular class together with the file of the class.
 * A component has a template, a stylesheet and a test file. Each other kind has only a test file.
 * A related file has the name of the class file with another extension, like `user-profile.html` for `user-profile.ts`.
 *
 * The folder of the class file gets the new name too, when it has the name of the class file without its type.
 */
class Angular2RenameExtension : JSRenameExtension {
  override fun getAdditionalFilesToRename(original: PsiElement,
                                          originalFile: PsiFile,
                                          newFileName: String): Map<PsiFileSystemItem, String> {
    if (original !is JSClass) return emptyMap()
    val kind = Angular2EntityKind.of(original)
                 ?.takeIf { findDecorator(original, it.decorator) != null }
               ?: return emptyMap()
    val dir = originalFile.containingDirectory ?: return emptyMap()
    val oldFileName = originalFile.virtualFile?.nameWithoutExtension ?: return emptyMap()
    val extensions = if (kind == Angular2EntityKind.COMPONENT) COMPONENT_EXTENSIONS else TEST_EXTENSIONS
    val result = mutableMapOf<PsiFileSystemItem, String>()
    for (extension in extensions) {
      dir.findFile("$oldFileName.$extension")?.let { result[it] = "$newFileName.$extension" }
    }
    newFolderName(dir, oldFileName, newFileName, kind)?.let { result[dir] = it }
    return result
  }

  /**
   * Gives `null` for the source folder of the application, like `src/app` of `src/app/app.ts`,
   * because the Angular CLI generates into it and does not create it for the class.
   * Gives `null` for a folder of a package or a root folder of the project, because other files use its path.
   * Gives `null` also when the parent folder already has a folder with the new name.
   */
  private fun newFolderName(dir: PsiDirectory, oldFileName: String, newFileName: String, kind: Angular2EntityKind): String? {
    val parent = dir.parentDirectory ?: return null
    if (isSourceRoot(parent) || isPackageOrRoot(dir)) return null
    val newName = Angular2FileNameConvention.newFolderName(dir.name, oldFileName, newFileName, kind) ?: return null
    if (newName == dir.name || parent.findSubdirectory(newName) != null) return null
    return newName
  }

  private fun isPackageOrRoot(dir: PsiDirectory): Boolean {
    val virtualFile = dir.virtualFile
    val fileIndex = ProjectFileIndex.getInstance(dir.project)
    return PackageJsonUtil.findChildPackageJsonFile(virtualFile) != null ||
           virtualFile == fileIndex.getContentRootForFile(virtualFile) ||
           virtualFile == fileIndex.getSourceRootForFile(virtualFile)
  }

  private fun isSourceRoot(dir: PsiDirectory): Boolean {
    val sourceDir = AngularConfigProvider.findAngularProject(dir.project, dir.virtualFile)?.sourceDir
    return if (sourceDir != null) sourceDir == dir.virtualFile else dir.name == "src"
  }

  private val TEST_EXTENSIONS = listOf("spec.ts")

  private val COMPONENT_EXTENSIONS = listOf("css", "scss", "sass", "less", "styl", "html", "ng.html") + TEST_EXTENSIONS

}
