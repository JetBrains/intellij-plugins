package org.intellij.prisma.completion

import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.PrismaConstants

class PrismaTypesCompletionTest : PrismaCompletionTestBase("completion/types") {
  fun testPrimitiveTypes() {
    val lookupElements = completeSelected(
      """
                model Model {
                  id <caret>
                }
            """.trimIndent(),
      """
                model Model {
                  id DateTime<caret>
                }
            """.trimIndent(),
      "DateTime"
    )
    assertSameElements(lookupElements.strings, PrismaConstants.PrimitiveTypes.ALL + "Model")
    checkLookupDocumentation(lookupElements, "DateTime")
  }

  fun testTypeDeclarations() {
    val lookupElements = completeSelected(
      """
                model User {}
                enum Lang {}
                type Ty {}
                model M {
                  language <caret>
                }
            """.trimIndent(),
      """
                model User {}
                enum Lang {}
                type Ty {}
                model M {
                  language Lang<caret>
                }
            """.trimIndent(),
      "Lang"
    )
    assertContainsElements(lookupElements.strings, "User", "Lang", "Ty", "M")
  }

  fun testContractNamedTypeInTypesBlock() {
    val lookupElements = getLookupElements(
      """
                // use prisma-8
                types {
                  Foo = String
                }
                model M {
                  f <caret>
                }
            """.trimIndent(),
    )
    assertThat(lookupElements.strings).contains("Foo", "M")
  }

  fun testNoDecimalInMongo() {
    val lookupElements = getLookupElements(
      """
                datasource db { 
                  provider = "mongodb" 
                }
                model M {
                  id <caret>
                }
            """.trimIndent(),
    )
    assertDoesntContain(lookupElements.strings, PrismaConstants.PrimitiveTypes.DECIMAL)
  }

  fun testContractNoUnsupportedType() {
    val lookupElements = getLookupElements(
      """
                // use prisma-8
                model M {
                  id <caret>
                }
            """.trimIndent(),
    )
    assertThat(lookupElements.strings).contains(PrismaConstants.PrimitiveTypes.STRING)
    assertThat(lookupElements.strings).doesNotContain(PrismaConstants.PrimitiveTypes.UNSUPPORTED)
  }

  fun testUnsupportedType() {
    val lookupElements = completeSelected(
      """
                model M {
                  id Uns<caret>
                }
            """.trimIndent(),
      """
                model M {
                  id Unsupported("<caret>")
                }
            """.trimIndent(),
      "Unsupported"
    )
    checkLookupDocumentation(lookupElements, "Unsupported")
  }

  fun testGlobalTypes() {
    checkLookupElementsInSplitSchema()
  }

  fun testGlobalTypesSchemaDir() {
    checkLookupElementsInSplitSchema("prisma/schema")
  }

  fun testTypesMonorepo() {
    checkLookupElementsInSplitSchema("module1/schema/feature1")
  }
}