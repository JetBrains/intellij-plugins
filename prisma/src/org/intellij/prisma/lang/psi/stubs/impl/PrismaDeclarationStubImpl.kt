// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang.psi.stubs.impl

import com.intellij.psi.stubs.IStubElementType
import com.intellij.psi.stubs.StubElement
import org.intellij.prisma.lang.psi.PrismaDeclaration
import org.intellij.prisma.lang.psi.stubs.PrismaDeclarationStub

open class PrismaDeclarationStubImpl<T : PrismaDeclaration>(
  parent: StubElement<*>?,
  elementType: IStubElementType<out StubElement<*>, *>,
  name: String?,
  override val namespaceName: String?,
) : PrismaNamedStubImpl<T>(parent, elementType, name), PrismaDeclarationStub<T>
