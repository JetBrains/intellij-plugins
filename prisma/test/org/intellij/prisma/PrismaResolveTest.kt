package org.intellij.prisma

import com.intellij.polySymbols.testFramework.checkGotoDeclaration
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.util.PsiTreeUtil
import org.intellij.prisma.lang.psi.PrismaDeclaration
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

  fun testFieldReferenceToFirstOfDuplicates() {
    checkLocalResolve("""
            model Post {
              id Int @id
              <target>name String
              name Int
            
              @@index([na<caret>me])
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

  fun testContractQualifiedTypeResolvesInItsNamespace() {
    checkLocalResolve(
      """
        // use prisma-8
        model User {
          id Int @id
        }

        namespace other {
          model User {
            id Int @id
          }
        }

        namespace auth {
          model <target>User {
            id Int @id
          }
        }

        model Post {
          id     Int @id
          author auth.Us<caret>er
        }
      """.trimIndent()
    )
  }

  fun testContractQualifiedTypeIgnoresOtherNamespaces() {
    assertNull(resolveAtCaret("// use prisma-8\nmodel User {\n  id Int\n}\nmodel Post {\n  author auth.Us<caret>er\n}"))
  }

  fun testContractQualifiedTypeResolvesInNamespaceOfOtherFile() {
    myFixture.addFileToProject("user.prisma", "// use prisma-8\nmodel User {\n  id Int\n}\nnamespace auth {\n  model User {\n    id Int\n  }\n}")
    val target = resolveInOtherFile("// use prisma-8\nmodel Post {\n  author auth.Us<caret>er\n}")
    assertEquals("auth", (target as? PrismaDeclaration)?.namespaceName)
  }

  /**
   * As in the Prisma 8 binder, a declaration with the name of the namespace does not hide the namespace.
   */
  fun testContractQualifiedTypeSkipsDeclarationWithNameOfNamespace() {
    val target = resolveAtCaret(
      "// use prisma-8\nenum auth {\n  A\n}\nnamespace auth {\n  model User {\n    id Int\n  }\n}\nmodel Post {\n  author auth.Us<caret>er\n}"
    )
    assertEquals("auth", (target as? PrismaDeclaration)?.namespaceName)
  }

  fun testContractResolveInOtherFileReadsNoAst() {
    myFixture.addFileToProject("user.prisma", "// use prisma-8\nnamespace auth {\n  model User {\n    id Int\n  }\n}")
    val target = resolveInOtherFile("// use prisma-8\nmodel Post {\n  author auth.Us<caret>er\n}")
    assertEquals("User", (target as? PrismaDeclaration)?.name)
    assertEquals("auth", (target as? PrismaDeclaration)?.namespaceName)
    assertFalse((target?.containingFile as PsiFileImpl).isContentsLoaded)
  }

  fun testContractTypeWithSpaceHasNoReference() {
    assertNull(referenceAtCaret("// use prisma-8\nnamespace auth {\n  model User {\n    id Int\n  }\n}\nmodel Post {\n  author supabase:auth.Us<caret>er\n}"))
  }

  fun testContractQualifiedTypeWithTooManySegmentsHasNoReference() {
    assertNull(referenceAtCaret("// use prisma-8\nnamespace a {\n  model b {\n    id Int\n  }\n}\nmodel Post {\n  author a.<caret>b.c\n}"))
  }

  fun testContractTypeResolvesInItsNamespaceFirst() {
    checkLocalResolve(
      """
        // use prisma-8
        namespace auth {
          model User {
            id Int @id
          }
        }

        model User {
          id Int @id
        }

        namespace app {
          model Post {
            id     Int @id
            author Us<caret>er
          }

          model <target>User {
            id Int @id
          }
        }
      """.trimIndent()
    )
  }

  fun testContractTypeResolvesAtTopLevelBeforeOtherNamespaces() {
    checkLocalResolve(
      """
        // use prisma-8
        namespace auth {
          model User {
            id Int @id
          }
        }

        namespace app {
          model Post {
            id     Int @id
            author Us<caret>er
          }
        }

        model <target>User {
          id Int @id
        }
      """.trimIndent()
    )
  }

  fun testContractFieldOfQualifiedType() {
    checkLocalResolve(
      """
        // use prisma-8
        model User {
          id Int @id
        }

        namespace auth {
          model User {
            <target>uid Int @id
          }
        }

        model Post {
          id       Int       @id
          authorId Int
          author   auth.User @relation(fields: [authorId], references: [u<caret>id])
        }
      """.trimIndent()
    )
  }

  fun testContractPrimitiveNameResolvesToDeclarationAtTopLevel() {
    checkLocalResolve(
      """
        // use prisma-8
        namespace auth {
          model String {
            id Int @id
          }
        }

        namespace app {
          model Post {
            id    Int @id
            title Str<caret>ing
          }
        }

        model <target>String {
          id Int @id
        }
      """.trimIndent()
    )
  }

  fun testContractPrimitiveNameDoesNotResolveInOtherNamespace() {
    assertNull(resolveAtCaret("// use prisma-8\nnamespace auth {\n  model String {\n    id Int\n  }\n}\nmodel Post {\n  title Str<caret>ing\n}"))
  }

  fun testContractFieldOfTypeWithPrimitiveName() {
    checkLocalResolve(
      """
        // use prisma-8
        model String {
          <target>sid Int @id
        }

        model Post {
          id      Int    @id
          titleId Int
          title   String @relation(fields: [titleId], references: [s<caret>id])
        }
      """.trimIndent()
    )
  }

  private fun referenceAtCaret(source: String): PsiReference? {
    val file = myFixture.configureByText("schema.prisma", source)
    return file.findReferenceAt(myFixture.caretOffset)
  }

  private fun resolveAtCaret(source: String): PsiElement? {
    val reference = referenceAtCaret(source)
    assertNotNull(reference)
    return reference?.resolve()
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