// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.completion.PrismaCompletionFixture
import org.intellij.prisma.completion.prismaCompletionFixture
import org.intellij.prisma.completion.strings
import org.intellij.prisma.lang.isPrismaContractText
import org.junit.jupiter.api.Test

@TestApplication
class PrismaContractTest {
  private val prisma: PrismaCompletionFixture by prismaCompletionFixture("contract")

  @Test
  fun testDirective() {
    assertThat(isPrismaContractText("// use prisma-8\nmodel M {}")).isTrue()
    assertThat(isPrismaContractText("// use prisma-next")).isTrue()
    assertThat(isPrismaContractText("//use  prisma-8 ")).isTrue()
    assertThat(isPrismaContractText("\n\n  // use prisma-8\n")).isTrue()

    assertThat(isPrismaContractText("/// use prisma-8")).isFalse()
    assertThat(isPrismaContractText("// use prisma-80")).isFalse()
    assertThat(isPrismaContractText("// use prisma-7")).isFalse()
    assertThat(isPrismaContractText("model M {}\n// use prisma-8")).isFalse()
  }

  @Test
  fun testNoPrisma7Keywords(): Unit = timeoutRunBlocking {
    assertThat(complete("// use prisma-8\nmodel M {}\n<caret>"))
      .contains("model", "enum")
      .doesNotContain("datasource", "generator")
  }

  @Test
  fun testKeywordsInNamespace(): Unit = timeoutRunBlocking {
    assertThat(complete("// use prisma-8\nnamespace auth {\n  <caret>\n}"))
      .contains("model", "enum", "type")
      .doesNotContain("datasource", "generator")
    assertThat(complete("// use prisma-8\nnamespace auth {\n  mo<caret>\n}")).contains("model")
  }

  @Test
  fun testNoNativeTypeAttributes(): Unit = timeoutRunBlocking {
    addDatasource()
    assertThat(complete("model M {\n  id String <caret>\n}")).contains("@db")
    assertThat(complete("// use prisma-8\nmodel M {\n  id String <caret>\n}")).contains("@id").doesNotContain("@db")
  }

  @Test
  fun testFieldAttributesAfterName(): Unit = timeoutRunBlocking {
    // In a contract, a name after the field type parses as the next field on the same line
    assertThat(complete("model M {\n  t String un<caret>\n}")).contains("@unique")
    assertThat(complete("// use prisma-8\nmodel M {\n  t String un<caret>\n}")).contains("@unique")
    assertThat(complete("// use prisma-8\nmodel M {\n  t String @id <caret>\n}")).contains("@map").doesNotContain("@id")
  }

  @Test
  fun testFieldAttributesBeforeNextField(): Unit = timeoutRunBlocking {
    // A field type can be on the next line, so the name takes the next field name as its type
    assertThat(complete("// use prisma-8\nmodel M {\n  t String un<caret>\n  name String\n}")).contains("@unique")
    assertThat(complete("// use prisma-8\nmodel M {\n  t String <caret>\n  name String\n}")).contains("@unique")
  }

  @Test
  fun testEnumValueAttributesAfterName(): Unit = timeoutRunBlocking {
    assertThat(complete("enum E {\n  A <caret>\n}")).contains("@map")
    assertThat(complete("// use prisma-8\nenum E {\n  A <caret>\n}")).contains("@map")
    assertThat(complete("// use prisma-8\nenum E {\n  A <caret>\n  B\n}")).contains("@map")
  }

  @Test
  fun testAttributesInMixin(): Unit = timeoutRunBlocking {
    // A mixin offers the attributes of the declaration kind of its keyword
    assertThat(complete("// use prisma-8\nmodel mixin Timestamps {\n  createdAt DateTime <caret>\n}")).contains("@map", "@default", "@unique")
    assertThat(complete("// use prisma-8\nmodel mixin Timestamps {\n  createdAt DateTime @map(\"c\") <caret>\n}")).contains("@unique").doesNotContain("@map")
    assertThat(complete("// use prisma-8\nmodel mixin Timestamps {\n  createdAt DateTime\n  @@<caret>\n}")).contains("@@index")
    assertThat(complete("// use prisma-8\ntype mixin Geo {\n  lat Float <caret>\n}")).contains("@map", "@default").doesNotContain("@unique")
    assertThat(complete("// use prisma-8\nenum mixin Common {\n  A <caret>\n}")).contains("@map")
  }

  @Test
  fun testNoFieldAttributesOnNewLine(): Unit = timeoutRunBlocking {
    assertThat(complete("// use prisma-8\nmodel M {\n  t String\n  <caret>\n}")).doesNotContain("@unique", "@map")
    assertThat(complete("// use prisma-8\nmodel M {\n  t String\n  <caret>\n  name String\n}")).doesNotContain("@unique", "@map")
  }

  @Test
  fun testNoPrisma7CompletionInCapabilities(): Unit = timeoutRunBlocking {
    assertThat(complete("// use prisma-8\ncapabilities {\n  <caret>\n}")).isEmpty()
    assertThat(complete("// use prisma-8\ncapabilities {\n  db.<caret>\n}")).isEmpty()
    assertThat(complete("// use prisma-8\ncapabilities {\n  db.returning <caret>\n}")).isEmpty()
    assertThat(complete("// use prisma-8\ncapabilities {\n  +<caret>\n}")).isEmpty()
  }

  @Test
  fun testNoNativeTypes(): Unit = timeoutRunBlocking {
    addDatasource()
    assertThat(complete("model M {\n  id String @db.<caret>\n}")).contains("VarChar")
    assertThat(complete("// use prisma-8\nmodel M {\n  id String @db.<caret>\n}")).isEmpty()
  }

  private fun addDatasource() {
    prisma.fixture.addFileToProject("datasource.prisma", "datasource db {\n  provider = \"postgresql\"\n}")
  }

  private suspend fun complete(text: String): List<String> = prisma.getLookupElements(text).strings
}
