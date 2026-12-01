// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.PrismaDialect
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.prismaDialect

class PrismaDialectTest : PrismaTestCase("") {
  fun testDialect() {
    assertThat(myFixture.configureByText(PrismaFileType, "// use prisma-8\nmodel M {}").prismaDialect).isEqualTo(PrismaDialect.PRISMA_8)
    assertThat(myFixture.configureByText(PrismaFileType, "model M {}").prismaDialect).isEqualTo(PrismaDialect.PRISMA_7)
  }
}
