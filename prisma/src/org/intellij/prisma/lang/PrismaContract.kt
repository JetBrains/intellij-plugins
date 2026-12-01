// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang

/**
 * The same directive as `isPrismaNextSchema` in `@prisma/language-server`.
 */
private val CONTRACT_DIRECTIVE = Regex("""\s*// *use +prisma-(?:next|8) *(?!\S)""")

/**
 * Returns `true` when [text] starts with the `// use prisma-8` or the `// use prisma-next` directive.
 * Only blank text can come before the directive.
 */
fun isPrismaContractText(text: CharSequence): Boolean = CONTRACT_DIRECTIVE.matchesAt(text, 0)
