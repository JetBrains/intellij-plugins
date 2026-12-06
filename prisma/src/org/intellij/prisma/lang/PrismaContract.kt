// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang

import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.impl.LoadTextUtil
import com.intellij.openapi.vfs.VirtualFile

/**
 * The same directive as `isPrismaNextSchema` in `@prisma/language-server`.
 */
private val CONTRACT_DIRECTIVE = Regex("""\s*// *use +prisma-(?:next|8) *(?!\S)""")

/**
 * Returns `true` when [text] starts with the `// use prisma-8` or the `// use prisma-next` directive.
 * Only blank text can come before the directive.
 */
fun isPrismaContractText(text: CharSequence): Boolean = CONTRACT_DIRECTIVE.matchesAt(text, 0)

private const val DIRECTIVE_WINDOW = 1024

/**
 * Answers as [isPrismaContractText] for a directive that ends in the first 1024 characters of [text], and `false` for a later one.
 * The function reads only these characters, so its time does not depend on the length of [text].
 * A document listener can call it for each change.
 */
fun isPrismaContractTextStart(text: CharSequence): Boolean {
  if (text.length <= DIRECTIVE_WINDOW) return isPrismaContractText(text)
  val match = CONTRACT_DIRECTIVE.matchAt(text.subSequence(0, DIRECTIVE_WINDOW), 0) ?: return false
  // A match that ends at the border of the window can continue after it.
  return match.range.last + 1 < DIRECTIVE_WINDOW
}

/**
 * Returns `true` when [file] is a Prisma file that starts with the contract directive.
 * Reads the document when it is in memory, and the file otherwise. Needs no PSI.
 */
fun isPrismaContractFile(file: VirtualFile): Boolean {
  if (!file.isValid || file.isDirectory || file.fileType != PrismaFileType) return false
  val text = FileDocumentManager.getInstance().getCachedDocument(file)?.immutableCharSequence ?: LoadTextUtil.loadText(file)
  return isPrismaContractText(text)
}
