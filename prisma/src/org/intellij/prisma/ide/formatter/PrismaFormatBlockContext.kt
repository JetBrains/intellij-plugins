package org.intellij.prisma.ide.formatter

import com.intellij.psi.codeStyle.CodeStyleSettings
import org.intellij.prisma.ide.formatter.settings.PrismaCodeStyleSettings
import org.intellij.prisma.lang.PrismaDialect
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.PrismaLanguage

/**
 * [dialect] is the dialect of the formatted file. A Prisma 8 contract follows the rules of the Prisma 8 formatter.
 */
class PrismaFormatBlockContext(settings: CodeStyleSettings, val dialect: PrismaDialect) {
  val commonSettings = settings.getCommonSettings(PrismaLanguage)
  val customSettings = settings.getCustomSettings(PrismaCodeStyleSettings::class.java)
  val indentSize: Int = settings.getIndentSize(PrismaFileType)
}