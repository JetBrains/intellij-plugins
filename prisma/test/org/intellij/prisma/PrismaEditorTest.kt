package org.intellij.prisma

import org.intellij.prisma.lang.PrismaFileType

class PrismaEditorTest : PrismaTestCase("") {
  fun testEnterInFile() {
    doEnterTest(
      """
                |model User {}
                |<caret>
                |model Account {}
            """.trimMargin(),
      """
                |model User {}
                |
                |<caret>
                |model Account {}
            """.trimMargin()
    )
  }

  fun testEnterInBlock() {
    doEnterTest(
      """
                |model User {
                |  id    Int     @id @default(autoincrement())<caret>
                |  email String  @unique
                |  name  String?
                |}
            """.trimMargin(),
      """
                |model User {
                |  id    Int     @id @default(autoincrement())
                |  <caret>
                |  email String  @unique
                |  name  String?
                |}
            """.trimMargin()
    )
  }

  fun testContractSingleQuotePair() {
    doTypeTest("// use prisma-8\nmodel M {\n  id String @map(<caret>)\n}", '\'', "// use prisma-8\nmodel M {\n  id String @map('<caret>')\n}")
  }

  fun testContractBacktickPair() {
    doTypeTest("// use prisma-8\nmodel M {\n  id String @default(sql<caret>)\n}", '`', "// use prisma-8\nmodel M {\n  id String @default(sql`<caret>`)\n}")
  }

  private fun doTypeTest(text: String, char: Char, expected: String) {
    myFixture.configureByText(PrismaFileType, text)
    myFixture.type(char)
    myFixture.checkResult(expected)
  }

  private fun doEnterTest(text: String, expected: String) {
    myFixture.configureByText(PrismaFileType, text)
    myFixture.type('\n')
    myFixture.checkResult(expected)
  }
}