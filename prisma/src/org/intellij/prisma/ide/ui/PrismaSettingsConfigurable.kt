// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.ui

import com.intellij.lang.typescript.lsp.bindPackage
import com.intellij.lang.typescript.lsp.createNodePackageField
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.options.UiDslUnnamedConfigurable
import com.intellij.openapi.project.Project
import com.intellij.ui.components.JBRadioButton
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.Cell
import com.intellij.ui.dsl.builder.Panel
import com.intellij.ui.dsl.builder.RightGap
import com.intellij.ui.dsl.builder.TopGap
import com.intellij.ui.dsl.builder.bind
import com.intellij.ui.dsl.builder.selected
import org.intellij.prisma.PrismaBundle
import org.intellij.prisma.ide.lsp.PrismaLspServerLoader
import org.intellij.prisma.ide.lsp.PrismaServiceMode
import org.intellij.prisma.ide.lsp.PrismaServiceSettings

class PrismaSettingsConfigurable(val project: Project) : UiDslUnnamedConfigurable.Simple(), Configurable {
  private val settings = PrismaServiceSettings.getInstance(project)

  override fun Panel.createContent() {
    group(PrismaBundle.message("prisma.settings.service.configurable.service.group")) {
      buttonsGroup {
        row {
          radioButton(PrismaBundle.message("prisma.settings.service.configurable.service.disabled"), PrismaServiceMode.DISABLED)
            .comment(PrismaBundle.message("prisma.settings.service.configurable.service.disabled.help"))
        }
        lateinit var enabled: Cell<JBRadioButton>
        row {
          enabled = radioButton(PrismaBundle.message("prisma.settings.service.configurable.service.lsp"), PrismaServiceMode.ENABLED)
            .comment(PrismaBundle.message("prisma.settings.service.configurable.service.lsp.help"))
        }
        indent {
          rowsRange {
            row {
              label(PrismaBundle.message("prisma.settings.service.configurable.service.package.heading")).gap(RightGap.SMALL)
              contextHelp(PrismaBundle.message("prisma.settings.service.configurable.service.languageServerPackage.help"))
            }.topGap(TopGap.SMALL)
            indent {
              // A Prisma 8 file gets its server from the Prisma CLI of the project, so the row has no field.
              row(PrismaBundle.message("prisma.settings.service.configurable.service.prisma8")) {
                @Suppress("DialogTitleCapitalization")
                text(PrismaBundle.message("prisma.settings.service.configurable.service.prisma8.source"))
              }
              row(PrismaBundle.message("prisma.settings.service.configurable.service.languageServerPackage")) {
                cell(createNodePackageField(project, PrismaLspServerLoader.packageDescriptor))
                  .align(AlignX.FILL)
                  .bindPackage(settings::lspServerPackage)
              }
            }
          }.visibleIf(enabled.selected)
        }
      }.apply {
        bind(settings::serviceMode)
      }
    }
  }

  override fun getDisplayName() = PrismaBundle.message("prisma.settings.configurable.title")
}