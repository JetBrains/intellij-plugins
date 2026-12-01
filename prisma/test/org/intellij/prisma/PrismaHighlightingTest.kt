package org.intellij.prisma

class PrismaHighlightingTest : PrismaTestCase("highlighting") {
  fun testSemanticHighlighting() {
    doTest()
  }

  fun testContractKeywords() {
    doTest()
  }

  fun testContractGenericBlock() {
    doTest()
  }

  fun testContractNamespace() {
    doTest()
  }

  fun testContractTaggedLiteral() {
    doTest()
  }

  fun testContractMixin() {
    doTest()
  }

  private fun doTest() {
    myFixture.configureByFile(getTestFileName())
    myFixture.checkHighlighting(false, true, false)
  }
}