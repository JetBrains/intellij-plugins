package org.intellij.prisma.lang.psi

interface PrismaBlock : PrismaElement {
  fun getMembers(): List<PrismaElement>

  fun findMemberByName(name: String): PrismaNamedElement?

  /**
   * The first member of each name.
   */
  fun getMembersByName(): Map<String, PrismaNamedElement>
}