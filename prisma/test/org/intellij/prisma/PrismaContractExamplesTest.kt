// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.application.EDT
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * The example contracts of prisma/orm (examples/ and some test/integration fixtures) parse without errors, and the highlighting, which runs the native
 * annotators and inspections, reports no errors.
 */
@TestApplication
class PrismaContractExamplesTest {
  private val prisma: PrismaFixture by prismaFixture("contractExamples")

  @Test
  fun testPrisma8Demo() = doTest()

  @Test
  fun testSupabase() = doTest()

  @Test
  fun testPostgisDemo() = doTest()

  @Test
  fun testMongoDemo() = doTest()

  @Test
  fun testMultiExtension() = doTest()

  @Test
  fun testPrismaNextMigration() = doTest()

  @Test
  fun testNativeEnums() = doTest()

  @Test
  fun testContractExtensions() = doTest()

  @Test
  fun testBetterAuth() = doTest()

  private fun doTest(): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      prisma.fixture.configureByFile(prisma.getTestFileName())
      val errors = prisma.fixture.doHighlighting(HighlightSeverity.ERROR).map(HighlightInfo::getDescription)
      assertThat(errors).isEmpty()
    }
  }
}
