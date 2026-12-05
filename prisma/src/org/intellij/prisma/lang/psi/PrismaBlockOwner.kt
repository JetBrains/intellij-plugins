// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang.psi

/**
 * An element whose members are in a block: a declaration or a contract mixin.
 */
interface PrismaBlockOwner : PrismaElement {
  fun getBlock(): PrismaBlock?
}
