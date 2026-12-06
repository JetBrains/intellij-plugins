// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.PrismaDialect
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.isPrismaContractText
import org.intellij.prisma.lang.isPrismaContractTextStart
import org.intellij.prisma.lang.prismaDialect

class PrismaDialectTest : PrismaTestCase("") {
  fun testDialect() {
    assertThat(myFixture.configureByText(PrismaFileType, "// use prisma-8\nmodel M {}").prismaDialect).isEqualTo(PrismaDialect.PRISMA_8)
    assertThat(myFixture.configureByText(PrismaFileType, "model M {}").prismaDialect).isEqualTo(PrismaDialect.PRISMA_7)
  }

  fun testContractTextStartReadsOnlyTheStartOfTheText() {
    val directive = "// use prisma-8"
    val body = "\nmodel M {}\n".repeat(1000)
    assertThat(isPrismaContractTextStart(directive + body)).isTrue()
    assertThat(isPrismaContractTextStart("model M {}$body")).isFalse()

    // The whole text has the directive, but not in the part that the function reads.
    val lateDirective = " ".repeat(2000) + directive + body
    assertThat(isPrismaContractText(lateDirective)).isTrue()
    assertThat(isPrismaContractTextStart(lateDirective)).isFalse()

    // The part that the function reads ends with `prisma-8`, and the next character makes it another word.
    val cutDirective = " ".repeat(1024 - directive.length) + directive + "0" + body
    assertThat(isPrismaContractText(cutDirective)).isFalse()
    assertThat(isPrismaContractTextStart(cutDirective)).isFalse()
  }
}
