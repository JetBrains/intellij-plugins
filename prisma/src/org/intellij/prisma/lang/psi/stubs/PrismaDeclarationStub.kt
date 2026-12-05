// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang.psi.stubs

import org.intellij.prisma.lang.psi.PrismaDeclaration

interface PrismaDeclarationStub<T : PrismaDeclaration> : PrismaNamedStub<T> {
  /**
   * The name of the namespace that holds the declaration, or `null` at the top level of the file.
   * The namespace has no stub, so the stub of the declaration keeps the name.
   */
  val namespaceName: String?
}
