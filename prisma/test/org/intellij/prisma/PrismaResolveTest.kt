package org.intellij.prisma

import com.intellij.polySymbols.testFramework.checkGotoDeclaration
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.intellij.prisma.lang.psi.PrismaNamedElement

private const val CARET = "<caret>"
private const val TARGET = "<target>"

class PrismaResolveTest : PrismaTestCase("resolve") {
  fun testTypeReference() {
    checkLocalResolve(
      """
            model Post {
              id        Int      @id @default(autoincrement())
              author    Us<caret>er?    @relation(fields: [authorId], references: [id])
            }
            
            model <target>User {
              id    Int     @id @default(autoincrement())
            }
        """.trimIndent()
    )
  }

  fun testTypeReferenceIgnoreConfigurationBlocks() {
    checkLocalResolve(
      """
            datasource Database {
              provider = "sqlite"
            }    
                
            model Post {
              id Int
              db Dat<caret>abase
            }
            
            model <target>Database {
              id Int
            }
        """.trimIndent()
    )
  }

  fun testFieldExpressionReference() {
    checkLocalResolve("""
            datasource db {
              provider = "postgresql"
            }
            model Post {
              id Int @id
              <target>name String
            
              @@index([na<caret>me(ops: TextMinMaxOps)], type: Brin)
            }
        """.trimIndent())
  }

  fun testFieldReference() {
    checkLocalResolve("""
            datasource db {
              provider = "postgresql"
            }
            model Post {
              id Int @id
              <target>name String
            
              @@index([na<caret>me], type: Brin)
            }
        """.trimIndent())
  }

  fun testFieldReferenceNamedArgument() {
    checkLocalResolve("""
            datasource db {
              provider = "postgresql"
            }
            model Post {
              id Int @id
              <target>name String
            
              @@index(fields: [na<caret>me], type: Brin)
            }
        """.trimIndent())
  }

  fun testRelationAttributeReferences() {
    checkLocalResolve("""
            model Post {
              id       Int    @id @default(autoincrement())
              title    String
              author   User   @relation(fields: [authorId], references: [i<caret>d], onDelete: Cascade)
              authorId Int
            }
            
            model User {
              <target>id    Int    @id @default(autoincrement())
              posts Post[]
            }
        """.trimIndent())
  }

  /**
   * An argument list keeps the arguments before a missing comma, so their references resolve.
   */
  fun testRelationFieldsBeforeMissingComma() {
    checkLocalResolve("""
            model Post {
              id       Int    @id @default(autoincrement())
              author   User   @relation(fields: [auth<caret>orId] references: [id])
              <target>authorId Int
            }

            model User {
              id    Int    @id @default(autoincrement())
              posts Post[]
            }
        """.trimIndent())
  }

  fun testBlockAttributeUniqueCompositeType() {
    checkLocalResolve("""
            datasource db {
              provider = "mongodb"
            }

            type City {
              <target>name String
            }

            type Address {
              number Int
              city   City
            }

            model User {
              id      Int     @id @map("_id")
              address Address

              @@unique([address.city.na<caret>me])
            }
        """.trimIndent())
  }

  fun testBlockAttributeIndexCompositeType() {
    checkLocalResolve("""
            datasource db {
              provider = "mongodb"
            }

            type City {
              <target>name String
            }

            type Address {
              number Int
              city   City
            }

            model User {
              id      Int     @id @map("_id")
              address Address

              @@index([address.city.na<caret>me])
            }
        """.trimIndent())
  }

  fun testLocalResolveHasPriority() {
    doGotoDeclarationTest("model <caret>Address", dir = true, expectedFileName = getTestFileName())
  }

  fun testGlobalModelResolve() {
    doGotoDeclarationTest("model <caret>Address", dir = true, expectedFileName = "address.prisma")
  }

  fun testSchemaNameReference() {
    checkGotoDeclarationFromText(
      """
        generator client {
          provider        = "prisma-client-js"
          previewFeatures = ["multiSchema"]
        }

        datasource db {
          provider = "postgresql"
          url      = ""
          schemas  = ["base-schema", "login"]
        }

        model User {
          id Int @id

          @@schema("base-schema")
        }

        model Account {
          id Int @id

          @@schema("base-schema")
        }
      """.trimIndent(),
      """@@schema("ba<caret>se-schema")""",
      """schemas  = ["<caret>base-schema", "login"]"""
    )
  }

  private fun checkGotoDeclarationFromText(source: String, fromSignature: String, declarationSignature: String) {
    myFixture.configureByText("schema.prisma", source)
    myFixture.checkGotoDeclaration(fromSignature, declarationSignature)
  }

  fun testContractQualifiedTypeHasNoReference() {
    myFixture.configureByText("schema.prisma", "// use prisma-8\nmodel User {\n  id Int\n}\nmodel Post {\n  author auth.Us<caret>er\n}")
    val reference = myFixture.file.findReferenceAt(myFixture.caretOffset)
    assertNull(reference)
  }

  fun testContractNamedTypeInTypesBlock() {
    checkLocalResolve(
      """
        // use prisma-8
        types {
          <target>Foo = String
        }

        model A {
          id Int @id
          f  F<caret>oo
        }
      """.trimIndent()
    )
  }

  fun testContractModelInNamespace() {
    checkLocalResolve(
      """
        // use prisma-8
        namespace app {
          model <target>User {
            id Int @id
          }
        }

        model Post {
          id     Int @id
          author Us<caret>er
        }
      """.trimIndent()
    )
  }

  fun testContractResolvesModelOfOtherContract() {
    myFixture.addFileToProject("user.prisma", "// use prisma-8\nmodel User {\n  id Int\n}")
    assertEquals("user.prisma", resolveInOtherFile("// use prisma-8\nmodel Post {\n  author Us<caret>er\n}")?.containingFile?.name)
  }

  fun testContractIgnoresModelOfPrisma7Schema() {
    myFixture.addFileToProject("user.prisma", "model User {\n  id Int\n}")
    assertNull(resolveInOtherFile("// use prisma-8\nmodel Post {\n  author Us<caret>er\n}"))
  }

  fun testPrisma7SchemaIgnoresModelOfContract() {
    myFixture.addFileToProject("user.prisma", "// use prisma-8\nmodel User {\n  id Int\n}")
    assertNull(resolveInOtherFile("model Post {\n  author Us<caret>er\n}"))
  }

  private fun resolveInOtherFile(source: String): PsiElement? {
    val file = myFixture.configureByText("post.prisma", source)
    return file.findReferenceAt(myFixture.caretOffset)?.resolve()
  }

  private fun checkLocalResolve(source: String): PrismaNamedElement {
    val targetOffset = findExpectedTargetOffset(source)
    val text = source.replace(TARGET, "")
    val file = myFixture.configureByText("schema.prisma", text)
    val reference = file.findReferenceAt(myFixture.caretOffset)
    val resolve = reference?.resolve()
    val expectedTarget =
      PsiTreeUtil.getParentOfType(file.findElementAt(targetOffset), PrismaNamedElement::class.java)
    assertNotNull(resolve)
    assertNotNull(expectedTarget)
    assertEquals(expectedTarget, resolve)
    return resolve as PrismaNamedElement
  }

  private fun findExpectedTargetOffset(source: String): Int {
    val targetOffset = source.indexOf(TARGET)
    val caretOffset = source.indexOf(CARET)
    check(targetOffset >= 0 && caretOffset >= 0)
    return if (targetOffset > caretOffset) {
      targetOffset - CARET.length
    }
    else {
      targetOffset
    }
  }
}