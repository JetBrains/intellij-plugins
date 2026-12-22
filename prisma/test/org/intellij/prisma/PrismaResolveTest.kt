package org.intellij.prisma

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.polySymbols.testFramework.checkGotoDeclaration
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.intellij.prisma.lang.psi.PrismaDeclaration
import org.intellij.prisma.lang.psi.PrismaNamedElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

private const val CARET = "<caret>"
private const val TARGET = "<target>"

@TestApplication
class PrismaResolveTest {
  private val prisma: PrismaFixture by prismaFixture("resolve")

  @Test
  fun testTypeReference(): Unit = timeoutRunBlocking {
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

  @Test
  fun testTypeReferenceIgnoreConfigurationBlocks(): Unit = timeoutRunBlocking {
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

  @Test
  fun testFieldExpressionReference(): Unit = timeoutRunBlocking {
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

  @Test
  fun testFieldReference(): Unit = timeoutRunBlocking {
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

  @Test
  fun testFieldReferenceToFirstOfDuplicates(): Unit = timeoutRunBlocking {
    checkLocalResolve("""
            model Post {
              id Int @id
              <target>name String
              name Int
            
              @@index([na<caret>me])
            }
        """.trimIndent())
  }

  @Test
  fun testFieldReferenceNamedArgument(): Unit = timeoutRunBlocking {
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

  @Test
  fun testRelationAttributeReferences(): Unit = timeoutRunBlocking {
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
  @Test
  fun testRelationFieldsBeforeMissingComma(): Unit = timeoutRunBlocking {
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

  @Test
  fun testBlockAttributeUniqueCompositeType(): Unit = timeoutRunBlocking {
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

  @Test
  fun testBlockAttributeIndexCompositeType(): Unit = timeoutRunBlocking {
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

  @Test
  fun testLocalResolveHasPriority() {
    prisma.doGotoDeclarationTest("model <caret>Address", dir = true, expectedFileName = prisma.getTestFileName())
  }

  @Test
  fun testGlobalModelResolve() {
    prisma.doGotoDeclarationTest("model <caret>Address", dir = true, expectedFileName = "address.prisma")
  }

  @Test
  fun testSchemaNameReference(): Unit = timeoutRunBlocking {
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

  private suspend fun checkGotoDeclarationFromText(source: String, fromSignature: String, declarationSignature: String) {
    prisma.fixture.configureByText("schema.prisma", source)
    withContext(Dispatchers.EDT) {
      prisma.fixture.checkGotoDeclaration(fromSignature, declarationSignature)
    }
  }

  @Test
  fun testContractQualifiedTypeResolvesInItsNamespace(): Unit = timeoutRunBlocking {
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

  @Test
  fun testContractQualifiedTypeIgnoresOtherNamespaces(): Unit = timeoutRunBlocking {
    assertNull(resolveAtCaret("// use prisma-8\nmodel User {\n  id Int\n}\nmodel Post {\n  author auth.Us<caret>er\n}"))
  }

  @Test
  fun testContractQualifiedTypeResolvesInNamespaceOfOtherFile(): Unit = timeoutRunBlocking {
    prisma.fixture.addFileToProject("user.prisma", "// use prisma-8\nmodel User {\n  id Int\n}\nnamespace auth {\n  model User {\n    id Int\n  }\n}")
    val target = resolveInOtherFile("// use prisma-8\nmodel Post {\n  author auth.Us<caret>er\n}")
    assertEquals("auth", readAction { (target as? PrismaDeclaration)?.namespaceName })
  }

  /**
   * As in the Prisma 8 binder, a declaration with the name of the namespace does not hide the namespace.
   */
  @Test
  fun testContractQualifiedTypeSkipsDeclarationWithNameOfNamespace(): Unit = timeoutRunBlocking {
    val target = resolveAtCaret(
      "// use prisma-8\nenum auth {\n  A\n}\nnamespace auth {\n  model User {\n    id Int\n  }\n}\nmodel Post {\n  author auth.Us<caret>er\n}"
    )
    assertEquals("auth", readAction { (target as? PrismaDeclaration)?.namespaceName })
  }

  @Test
  fun testContractResolveInOtherFileReadsNoAst(): Unit = timeoutRunBlocking {
    prisma.fixture.addFileToProject("user.prisma", "// use prisma-8\nnamespace auth {\n  model User {\n    id Int\n  }\n}")
    val target = resolveInOtherFile("// use prisma-8\nmodel Post {\n  author auth.Us<caret>er\n}")
    readAction {
      assertEquals("User", (target as? PrismaDeclaration)?.name)
      assertEquals("auth", (target as? PrismaDeclaration)?.namespaceName)
      assertFalse((target?.containingFile as PsiFileImpl).isContentsLoaded)
    }
  }

  @Test
  fun testContractTypeWithSpaceHasNoReference(): Unit = timeoutRunBlocking {
    assertNull(referenceAtCaret("// use prisma-8\nnamespace auth {\n  model User {\n    id Int\n  }\n}\nmodel Post {\n  author supabase:auth.Us<caret>er\n}"))
  }

  @Test
  fun testContractQualifiedTypeWithTooManySegmentsHasNoReference(): Unit = timeoutRunBlocking {
    assertNull(referenceAtCaret("// use prisma-8\nnamespace a {\n  model b {\n    id Int\n  }\n}\nmodel Post {\n  author a.<caret>b.c\n}"))
  }

  @Test
  fun testContractTypeResolvesInItsNamespaceFirst(): Unit = timeoutRunBlocking {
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

  @Test
  fun testContractTypeResolvesAtTopLevelBeforeOtherNamespaces(): Unit = timeoutRunBlocking {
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

  @Test
  fun testContractFieldOfQualifiedType(): Unit = timeoutRunBlocking {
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

  @Test
  fun testContractPrimitiveNameResolvesToDeclarationAtTopLevel(): Unit = timeoutRunBlocking {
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

  @Test
  fun testContractPrimitiveNameDoesNotResolveInOtherNamespace(): Unit = timeoutRunBlocking {
    assertNull(resolveAtCaret("// use prisma-8\nnamespace auth {\n  model String {\n    id Int\n  }\n}\nmodel Post {\n  title Str<caret>ing\n}"))
  }

  @Test
  fun testContractFieldOfTypeWithPrimitiveName(): Unit = timeoutRunBlocking {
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

  private suspend fun referenceAtCaret(source: String): PsiReference? {
    val file = prisma.fixture.configureByText("schema.prisma", source)
    return readAction { file.findReferenceAt(prisma.fixture.caretOffset) }
  }

  private suspend fun resolveAtCaret(source: String): PsiElement? {
    val reference = referenceAtCaret(source)
    assertNotNull(reference)
    return readAction { reference?.resolve() }
  }

  @Test
  fun testContractNamedTypeInTypesBlock(): Unit = timeoutRunBlocking {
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

  @Test
  fun testContractModelInNamespace(): Unit = timeoutRunBlocking {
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

  @Test
  fun testContractResolvesModelOfOtherContract(): Unit = timeoutRunBlocking {
    prisma.fixture.addFileToProject("user.prisma", "// use prisma-8\nmodel User {\n  id Int\n}")
    assertEquals("user.prisma", resolveInOtherFile("// use prisma-8\nmodel Post {\n  author Us<caret>er\n}")?.containingFile?.name)
  }

  @Test
  fun testContractIgnoresModelOfPrisma7Schema(): Unit = timeoutRunBlocking {
    prisma.fixture.addFileToProject("user.prisma", "model User {\n  id Int\n}")
    assertNull(resolveInOtherFile("// use prisma-8\nmodel Post {\n  author Us<caret>er\n}"))
  }

  @Test
  fun testPrisma7SchemaIgnoresModelOfContract(): Unit = timeoutRunBlocking {
    prisma.fixture.addFileToProject("user.prisma", "// use prisma-8\nmodel User {\n  id Int\n}")
    assertNull(resolveInOtherFile("model Post {\n  author Us<caret>er\n}"))
  }

  private suspend fun resolveInOtherFile(source: String): PsiElement? {
    val file = prisma.fixture.configureByText("post.prisma", source)
    return readAction { file.findReferenceAt(prisma.fixture.caretOffset)?.resolve() }
  }

  private suspend fun checkLocalResolve(source: String): PrismaNamedElement {
    val targetOffset = findExpectedTargetOffset(source)
    val text = source.replace(TARGET, "")
    val file = prisma.fixture.configureByText("schema.prisma", text)
    val (resolve, expectedTarget) = readAction {
      val reference = file.findReferenceAt(prisma.fixture.caretOffset)
      reference?.resolve() to PsiTreeUtil.getParentOfType(file.findElementAt(targetOffset), PrismaNamedElement::class.java)
    }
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