// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs.index

import com.intellij.lang.ecmascript6.index.ES6FileIncludeProvider
import com.intellij.lang.ecmascript6.index.JSFrameworkFileIncludeProvider
import com.intellij.lang.ecmascript6.psi.ES6ImportDeclaration
import com.intellij.lang.ecmascript6.psi.impl.ES6ImportPsiUtil
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.include.FileIncludeInfo
import com.intellij.util.indexing.FileContent
import org.jetbrains.vuejs.lang.html.VueFileType

/**
 * ES6FileIncludeProvider doesn't work for vue files but we need these files in index for building ts imports graph
 * @see ES6FileIncludeProvider
 */
class VueFileIncludeProvider : JSFrameworkFileIncludeProvider(VueFileType) {
  override fun getIncludeInfos(content: FileContent): Array<FileIncludeInfo> {
    if (!ES6FileIncludeProvider.checkTextHasImportKeyword(content)) return emptyArray()

    return createFileIncludeInfos(content.psiFile)
  }

  override fun getImportDeclarations(file: PsiFile): List<ES6ImportDeclaration> {
    // FIXME: FileIncludeProvider result must depend _only_ on FileContent -- while findModule() relies on <script src='...'>
    //        (see tryResolveSrcReference() in findModule)
    //        Hence, the exact index data will depend on the ordering between host file and src-ed file modifications
    //        -- which is UB.
    return (findModule(file, false)?.let { ES6ImportPsiUtil.getImportDeclarations(it) } ?: emptyList()) +
           (findModule(file, true)?.let { ES6ImportPsiUtil.getImportDeclarations(it) } ?: emptyList())
  }
}
