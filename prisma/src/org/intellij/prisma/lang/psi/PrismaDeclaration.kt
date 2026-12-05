package org.intellij.prisma.lang.psi

interface PrismaDeclaration : PrismaNameIdentifierOwner, PrismaDocumentationOwner {
  /**
   * The name of the namespace that holds the declaration, or `null` at the top level of the file.
   */
  val namespaceName: String?

  fun getBlock(): PrismaBlock?

  fun getMembers(): List<PrismaMemberDeclaration>

  fun findMemberByName(name: String): PrismaMemberDeclaration?
}