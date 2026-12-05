// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang.psi.stubs.impl

import com.intellij.psi.stubs.IStubElementType
import com.intellij.psi.stubs.StubElement
import org.intellij.prisma.lang.psi.PrismaGenericBlockDeclaration
import org.intellij.prisma.lang.psi.stubs.PrismaGenericBlockDeclarationStub

class PrismaGenericBlockDeclarationStubImpl(
  parent: StubElement<*>?,
  elementType: IStubElementType<out StubElement<*>, *>,
  name: String?,
  namespaceName: String?,
) : PrismaDeclarationStubImpl<PrismaGenericBlockDeclaration>(parent, elementType, name, namespaceName), PrismaGenericBlockDeclarationStub
