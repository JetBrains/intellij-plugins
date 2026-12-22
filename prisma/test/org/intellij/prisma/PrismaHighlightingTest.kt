package org.intellij.prisma

import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test

@TestApplication
class PrismaHighlightingTest {
  private val prisma: PrismaFixture by prismaFixture("highlighting")

  @Test
  fun testSemanticHighlighting() {
    doTest()
  }

  @Test
  fun testContractKeywords() {
    doTest()
  }

  @Test
  fun testContractGenericBlock() {
    doTest()
  }

  @Test
  fun testContractNamespace() {
    doTest()
  }

  @Test
  fun testContractTaggedLiteral() {
    doTest()
  }

  @Test
  fun testContractMixin() {
    doTest()
  }

  @Test
  fun testContractCapabilities() {
    doTest()
  }

  @Test
  fun testPrisma7RejectsPrisma8Syntax() {
    doTest()
  }

  @Test
  fun testContractHasNoDialectErrors() {
    doTest()
  }

  private fun doTest() {
    prisma.fixture.configureByFile(prisma.getTestFileName())
    prisma.fixture.checkHighlighting(false, true, false)
  }
}