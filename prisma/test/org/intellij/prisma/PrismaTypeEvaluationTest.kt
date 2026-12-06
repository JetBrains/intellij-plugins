// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.DumbModeTestUtils
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.psi.PrismaFieldDeclaration
import org.intellij.prisma.lang.types.isList
import org.intellij.prisma.lang.types.isOptional
import org.intellij.prisma.lang.types.typeText

class PrismaTypeEvaluationTest : PrismaTestCase("") {
  fun testTypeText() {
    val file = myFixture.configureByText(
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
    val actual = PsiTreeUtil.findChildrenOfType(file, PrismaFieldDeclaration::class.java).map {
      "${it.name}: ${it.type.typeText} list=${it.type.isList()} optional=${it.type.isOptional()}"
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

  fun testContractScalarTypeDuringIndexing() {
    val file = myFixture.configureByText(PrismaFileType, "// use prisma-8\nmodel M {\n  i Int\n}")
    var actual = emptyList<String>()
    DumbModeTestUtils.runInDumbModeSynchronously(project) {
      actual = runReadActionBlocking {
        PsiTreeUtil.findChildrenOfType(file, PrismaFieldDeclaration::class.java).map { it.type.typeText }
      }
    }
    assertThat(actual).containsExactly("Int")
  }
}
