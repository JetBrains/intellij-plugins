// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import org.assertj.core.api.Assertions.assertThat

/**
 * The example contracts of prisma/orm (examples/ and some test/integration fixtures) parse without errors, and the highlighting, which runs the native
 * annotators and inspections, reports no errors.
 */
class PrismaContractExamplesTest : PrismaTestCase("contractExamples") {
  fun testPrisma8Demo() = doTest()

  fun testSupabase() = doTest()

  fun testPostgisDemo() = doTest()

  fun testMongoDemo() = doTest()

  fun testMultiExtension() = doTest()

  fun testPrismaNextMigration() = doTest()

  fun testNativeEnums() = doTest()

  fun testContractExtensions() = doTest()

  fun testBetterAuth() = doTest()

  private fun doTest() {
    myFixture.configureByFile(getTestFileName())
    val errors = myFixture.doHighlighting(HighlightSeverity.ERROR).map(HighlightInfo::getDescription)
    assertThat(errors).isEmpty()
  }
}
