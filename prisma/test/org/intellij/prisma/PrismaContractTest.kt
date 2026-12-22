// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.completion.PrismaCompletionTestBase
import org.intellij.prisma.lang.isPrismaContractText

class PrismaContractTest : PrismaCompletionTestBase("contract") {
  fun testDirective() {
    assertTrue(isPrismaContractText("// use prisma-8\nmodel M {}"))
    assertTrue(isPrismaContractText("// use prisma-next"))
    assertTrue(isPrismaContractText("//use  prisma-8 "))
    assertTrue(isPrismaContractText("\n\n  // use prisma-8\n"))

    assertFalse(isPrismaContractText("/// use prisma-8"))
    assertFalse(isPrismaContractText("// use prisma-80"))
    assertFalse(isPrismaContractText("// use prisma-7"))
    assertFalse(isPrismaContractText("model M {}\n// use prisma-8"))
  }

  fun testNoPrisma7Keywords() {
    val lookupStrings = complete("// use prisma-8\nmodel M {}\n<caret>")
    assertContainsElements(lookupStrings, "model", "enum")
    assertDoesntContain(lookupStrings, "datasource", "generator")
  }

  fun testKeywordsInNamespace() {
    assertThat(complete("// use prisma-8\nnamespace auth {\n  <caret>\n}"))
      .contains("model", "enum", "type")
      .doesNotContain("datasource", "generator")
    assertThat(complete("// use prisma-8\nnamespace auth {\n  mo<caret>\n}")).contains("model")
  }

  fun testNoNativeTypeAttributes() {
    addDatasource()
    assertThat(complete("model M {\n  id String <caret>\n}")).contains("@db")
    assertThat(complete("// use prisma-8\nmodel M {\n  id String <caret>\n}")).contains("@id").doesNotContain("@db")
  }

  fun testFieldAttributesAfterName() {
    // In a contract, a name after the field type parses as the next field on the same line
    assertThat(complete("model M {\n  t String un<caret>\n}")).contains("@unique")
    assertThat(complete("// use prisma-8\nmodel M {\n  t String un<caret>\n}")).contains("@unique")
    assertThat(complete("// use prisma-8\nmodel M {\n  t String @id <caret>\n}")).contains("@map").doesNotContain("@id")
  }

  fun testFieldAttributesBeforeNextField() {
    // A field type can be on the next line, so the name takes the next field name as its type
    assertThat(complete("// use prisma-8\nmodel M {\n  t String un<caret>\n  name String\n}")).contains("@unique")
    assertThat(complete("// use prisma-8\nmodel M {\n  t String <caret>\n  name String\n}")).contains("@unique")
  }

  fun testEnumValueAttributesAfterName() {
    assertThat(complete("enum E {\n  A <caret>\n}")).contains("@map")
    assertThat(complete("// use prisma-8\nenum E {\n  A <caret>\n}")).contains("@map")
    assertThat(complete("// use prisma-8\nenum E {\n  A <caret>\n  B\n}")).contains("@map")
  }

  fun testAttributesInMixin() {
    // A mixin offers the attributes of the declaration kind of its keyword
    assertThat(complete("// use prisma-8\nmodel mixin Timestamps {\n  createdAt DateTime <caret>\n}")).contains("@map", "@default", "@unique")
    assertThat(complete("// use prisma-8\nmodel mixin Timestamps {\n  createdAt DateTime @map(\"c\") <caret>\n}")).contains("@unique").doesNotContain("@map")
    assertThat(complete("// use prisma-8\nmodel mixin Timestamps {\n  createdAt DateTime\n  @@<caret>\n}")).contains("@@index")
    assertThat(complete("// use prisma-8\ntype mixin Geo {\n  lat Float <caret>\n}")).contains("@map", "@default").doesNotContain("@unique")
    assertThat(complete("// use prisma-8\nenum mixin Common {\n  A <caret>\n}")).contains("@map")
  }

  fun testNoFieldAttributesOnNewLine() {
    assertThat(complete("// use prisma-8\nmodel M {\n  t String\n  <caret>\n}")).doesNotContain("@unique", "@map")
    assertThat(complete("// use prisma-8\nmodel M {\n  t String\n  <caret>\n  name String\n}")).doesNotContain("@unique", "@map")
  }

  fun testNoPrisma7CompletionInCapabilities() {
    assertThat(complete("// use prisma-8\ncapabilities {\n  <caret>\n}")).isEmpty()
    assertThat(complete("// use prisma-8\ncapabilities {\n  db.<caret>\n}")).isEmpty()
    assertThat(complete("// use prisma-8\ncapabilities {\n  db.returning <caret>\n}")).isEmpty()
    assertThat(complete("// use prisma-8\ncapabilities {\n  +<caret>\n}")).isEmpty()
  }

  fun testNoNativeTypes() {
    addDatasource()
    assertContainsElements(complete("model M {\n  id String @db.<caret>\n}"), "VarChar")
    assertEmpty(complete("// use prisma-8\nmodel M {\n  id String @db.<caret>\n}"))
  }

  private fun addDatasource() {
    myFixture.addFileToProject("datasource.prisma", "datasource db {\n  provider = \"postgresql\"\n}")
  }

  private fun complete(text: String): List<String> = getLookupElements(text).strings
}
