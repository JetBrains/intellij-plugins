// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.DumbModeTestUtils
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.psi.PrismaFieldDeclaration
import org.intellij.prisma.lang.types.isList
import org.intellij.prisma.lang.types.isOptional
import org.intellij.prisma.lang.types.typeText
import org.junit.jupiter.api.Test

@TestApplication
class PrismaTypeEvaluationTest {
  private val prisma: PrismaFixture by prismaFixture("")

  @Test
  fun testTypeText(): Unit = timeoutRunBlocking {
    val file = withContext(Dispatchers.EDT) {
      prisma.fixture.configureByText(
        PrismaFileType,
        """
          // use prisma-8
          model M {
            plain               String
            optional            String?
            list                String[]
            optionalList        String[]?
            nullableList        String?[]
            nullableOptional    String?[]?
            unsupportedList     Unsupported("x")[]
            inNamespace         auth.User
            inSpace             supabase:auth.User?
            primitiveName       auth.Int[]
            missingSegment      auth.
          }
        """.trimIndent(),
      )
    }
    val actual = readAction {
      PsiTreeUtil.findChildrenOfType(file, PrismaFieldDeclaration::class.java).map {
        "${it.name}: ${it.type.typeText} list=${it.type.isList()} optional=${it.type.isOptional()}"
      }
    }
    assertThat(actual).containsExactly(
      "plain: String list=false optional=false",
      "optional: String? list=false optional=true",
      "list: String[] list=true optional=false",
      "optionalList: String[]? list=true optional=true",
      "nullableList: String?[] list=true optional=true",
      "nullableOptional: String?[]? list=true optional=true",
      "unsupportedList: Unsupported(\"x\")[] list=true optional=false",
      "inNamespace: auth.User list=false optional=false",
      "inSpace: supabase:auth.User? list=false optional=true",
      "primitiveName: auth.Int[] list=true optional=false",
      "missingSegment:  list=false optional=false",
    )
  }

  @Test
  fun testContractScalarTypeDuringIndexing(): Unit = timeoutRunBlocking {
    val file = withContext(Dispatchers.EDT) {
      prisma.fixture.configureByText(PrismaFileType, "// use prisma-8\nmodel M {\n  i Int\n}")
    }
    var actual = emptyList<String>()
    DumbModeTestUtils.runInDumbModeSynchronously(prisma.fixture.project) {
      actual = runReadActionBlocking {
        PsiTreeUtil.findChildrenOfType(file, PrismaFieldDeclaration::class.java).map { it.type.typeText }
      }
    }
    assertThat(actual).containsExactly("Int")
  }
}
