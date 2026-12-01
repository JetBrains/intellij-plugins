// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang

import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.intellij.prisma.lang.psi.PrismaFile

/**
 * The language version of a `.prisma` file and the rules that differ between the versions.
 * A contract, a file that starts with the `// use prisma-8` or `// use prisma-next` directive, is [PRISMA_8].
 * Every other file is [PRISMA_7].
 *
 * A feature that behaves differently in a contract asks [PsiFile.prismaDialect] for the rule.
 * Without the PSI, other code asks [prismaDialectOf].
 */
enum class PrismaDialect(
  /** `datasource` and `generator` blocks, their fields, and the native type attributes such as `@db.VarChar` exist. */
  val hasDatasources: Boolean,
  /** The Prisma 7 language server serves the file: its diagnostics and its formatter apply. */
  val isServedByPrisma7Server: Boolean,
) {
  PRISMA_7(
    hasDatasources = true,
    isServedByPrisma7Server = true,
  ),
  PRISMA_8(
    hasDatasources = false,
    isServedByPrisma7Server = false,
  ),
}

/**
 * The dialect of the file. A file of another language is [PrismaDialect.PRISMA_7].
 */
val PsiFile.prismaDialect: PrismaDialect
  get() {
    if (this !is PrismaFile) return PrismaDialect.PRISMA_7
    return CachedValuesManager.getCachedValue(this) {
      CachedValueProvider.Result.create(prismaDialectOf(viewProvider.contents), this)
    }
  }

/**
 * The dialect of a `.prisma` file with the content [text].
 * Use it only where the PSI is not available. Otherwise, ask [PsiFile.prismaDialect].
 */
fun prismaDialectOf(text: CharSequence): PrismaDialect =
  if (isPrismaContractText(text)) PrismaDialect.PRISMA_8 else PrismaDialect.PRISMA_7
