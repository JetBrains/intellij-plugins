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
 * Without the PSI, the lexer reads the directive.
 * The parser reads the dialect from the tokens: the Prisma 7 lexer gives keyword tokens, and the contract lexer gives identifiers.
 * So one grammar parses both dialects, and a change of the directive relexes and reparses the whole file.
 * One [PrismaLanguage] serves both dialects. A dialect language would need a new view provider when the directive changes.
 */
enum class PrismaDialect(
  /** The lexer gives keywords their own tokens. A Prisma 8 keyword is an identifier, so the annotator colors it. */
  val hasKeywordTokens: Boolean,
  /** `datasource` and `generator` blocks, their fields, and the native type attributes such as `@db.VarChar` exist. */
  val hasDatasources: Boolean,
  /**
   * The Prisma 7 elements that Prisma 8 does not have exist: `@updatedAt`, `@ignore`, `@@ignore`, `@@schema`, `@@fulltext`,
   * `@shardKey`, `@@shardKey`, the `Unsupported` type, and the `@default` functions other than `now()` and `autoincrement()`.
   */
  val hasPrisma7OnlyElements: Boolean,
  /**
   * The Prisma 8 constructs exist: a generic block, `namespace`, `types`, `capabilities`, a mixin, a mixin inclusion, a qualified type, type arguments,
   * `T?[]`, a tagged literal, an object literal, an enum value with a value, and a key without a value.
   * An enum can have no name, and a member can start on the line of the member before it.
   * A Prisma 7 file reports each of them, see `PrismaDialectAnnotator`.
   * A space or a tab after `@` is not in the list: the Prisma 7 parser accepts it too.
   */
  val hasPrisma8Syntax: Boolean,
  /**
   * A declaration that a bare type name sees comes before the scalar type of that name, as in the Prisma 8 binder.
   * Prisma 7 rejects a declaration with the name of a scalar type, so there the name is always the scalar type.
   */
  val declarationShadowsScalarType: Boolean,
  /** The Prisma 7 language server serves the file: its diagnostics and its formatter apply. */
  val isServedByPrisma7Server: Boolean,
  /**
   * The file uses the Prisma 8 language server of the project, `prisma lsp`, when that server runs.
   * While it runs, it is the only source of the smart features of the file, see `isServedByPrisma8Server`.
   */
  val usesPrisma8Server: Boolean,
  /**
   * The native formatter aligns and indents as the Prisma 8 formatter (psl-parser/src/format/emit.ts in prisma/orm).
   * The spacing asks this rule only for a field attribute after a comment inside a member: in Prisma 8, the attribute goes on its own line.
   * For the blank lines, the spacing asks the three rules below.
   */
  val formatsAsPrisma8: Boolean,
  /**
   * Top-level declarations are separated by exactly one blank line.
   * Otherwise a blank line of the source stays, at most one.
   * The Prisma 8 formatter always separates them. The Prisma 7 language server keeps the source.
   */
  val alwaysBlankLineBetweenTopLevelDeclarations: Boolean,
  /**
   * A blank line of the source between two block attributes stays, at most one.
   * This also applies when a comment on its own line is between them.
   * The Prisma 7 language server puts the block attributes of a block in one group without blank lines.
   */
  val keepsBlankLineBetweenBlockAttributes: Boolean,
  /**
   * A blank line between a comment on its own line and the regular member after it stays.
   * A block attribute after such a comment never keeps it.
   * The Prisma 8 formatter attaches a leading comment to its member, so it drops the blank line in both cases.
   */
  val keepsBlankLineAfterLeadingComment: Boolean,
) {
  PRISMA_7(
    hasKeywordTokens = true,
    hasDatasources = true,
    hasPrisma7OnlyElements = true,
    hasPrisma8Syntax = false,
    declarationShadowsScalarType = false,
    isServedByPrisma7Server = true,
    usesPrisma8Server = false,
    formatsAsPrisma8 = false,
    alwaysBlankLineBetweenTopLevelDeclarations = false,
    keepsBlankLineBetweenBlockAttributes = false,
    keepsBlankLineAfterLeadingComment = true,
  ),
  PRISMA_8(
    hasKeywordTokens = false,
    hasDatasources = false,
    hasPrisma7OnlyElements = false,
    hasPrisma8Syntax = true,
    declarationShadowsScalarType = true,
    isServedByPrisma7Server = false,
    usesPrisma8Server = true,
    formatsAsPrisma8 = true,
    alwaysBlankLineBetweenTopLevelDeclarations = true,
    keepsBlankLineBetweenBlockAttributes = true,
    keepsBlankLineAfterLeadingComment = false,
  ),
}

/**
 * The dialect of the file. A file of another language is [PrismaDialect.PRISMA_7].
 */
val PsiFile.prismaDialect: PrismaDialect
  get() {
    if (this !is PrismaFile) return PrismaDialect.PRISMA_7
    return CachedValuesManager.getCachedValue(this) {
      val dialect = if (isPrismaContractText(viewProvider.contents)) PrismaDialect.PRISMA_8 else PrismaDialect.PRISMA_7
      CachedValueProvider.Result.create(dialect, this)
    }
  }
