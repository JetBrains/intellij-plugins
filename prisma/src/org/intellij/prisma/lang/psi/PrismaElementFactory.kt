package org.intellij.prisma.lang.psi

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.IncorrectOperationException
import com.intellij.util.asSafely
import org.intellij.prisma.lang.PrismaConstants
import org.intellij.prisma.lang.PrismaDialect
import org.intellij.prisma.lang.PrismaLanguage
import org.jetbrains.annotations.NonNls

object PrismaElementFactory {
  fun createFile(project: Project, @NonNls text: String): PrismaFile =
    PsiFileFactory.getInstance(project).createFileFromText(
      "dummy.prisma", PrismaLanguage, text, false, true
    ) as PrismaFile

  private inline fun <reified T : PrismaElement> createElement(project: Project, text: String): T? =
    PsiTreeUtil.findChildOfType(createFile(project, text), T::class.java, true)

  /**
   * The identifier [name] as the lexer of [dialect] reads it. A contract identifier such as `_base` is no Prisma 7 identifier.
   */
  fun createIdentifier(project: Project, name: String, dialect: PrismaDialect): PsiElement =
    createElement<PrismaModelDeclaration>(project, when (dialect) {
      PrismaDialect.PRISMA_7 -> "model $name {}"
      PrismaDialect.PRISMA_8 -> "// use prisma-8\nmodel $name {}"
    })?.nameIdentifier
    ?: throw IncorrectOperationException("Invalid identifier: $name")

  fun createStringLiteralExpression(project: Project, text: String): PsiElement =
    createElement<PrismaDatasourceDeclaration>(project, """
      datasource db {
        provider = "$text"
      }
    """.trimIndent())
      ?.let {
        it.findMemberByName(PrismaConstants.DatasourceFields.PROVIDER)
          ?.asSafely<PrismaKeyValue>()
          ?.expression
          ?.asSafely<PrismaStringLiteralExpression>()
      }
    ?: throw IncorrectOperationException("Invalid string literal expression: $text")
}