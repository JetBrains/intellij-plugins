// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.lsp

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.EditorNotificationPanel
import com.intellij.ui.EditorNotificationProvider
import icons.PrismaIcons
import org.intellij.prisma.PrismaBundle
import org.intellij.prisma.lang.isPrismaContractFile
import java.util.function.Function
import javax.swing.JComponent

private val LOG = logger<Prisma8UnservedContractEditorNotificationProvider>()
private val LOGGED_BANNER: Key<String> = Key.create("prisma.lsp.prisma8.unserved.banner.logged")

/**
 * Tells the user why a contract has no language server features while the Prisma 8 language server runs:
 * the file is not in the contract of `prisma.config.ts`.
 * `PrismaConfigStatusEditorNotificationProvider` shows the banner of a config that the server could not load.
 * The banner opens the config. The IDE does not change it, because a new contract file changes the data model of the project.
 */
class Prisma8UnservedContractEditorNotificationProvider : EditorNotificationProvider, DumbAware {
  override fun collectNotificationData(project: Project, file: VirtualFile): Function<in FileEditor, out JComponent?>? {
    if (!isPrisma8LspEnabled() || !isPrismaContractFile(file)) return null
    val server = Prisma8ServerState.getInstance(project).runningServerFor(file)
    val unserved = server?.let { findUnservedContract(it, file) }?.takeUnless { it.isConfigLoadFailed }
    LOG.logBannerChange(file, LOGGED_BANNER, unserved?.let {
      "Showing the banner of a contract without the ${server?.presentableName} language server in ${file.path}: " +
      "the server loaded ${it.config.path} and published no diagnostics for the file, so the file is not in the contract of the config"
    })
    if (unserved == null) return null

    return Function { fileEditor ->
      val panel = EditorNotificationPanel(fileEditor, EditorNotificationPanel.Status.Warning)
      panel.icon(PrismaIcons.Prisma)
      val configName = unserved.config.name
      panel.text = PrismaBundle.message("prisma.lsp.prisma8.contract.not.in.config", configName)
      panel.createActionLabel(PrismaBundle.message("prisma.lsp.prisma8.open.config", configName)) {
        OpenFileDescriptor(project, unserved.config).navigate(true)
      }
      panel
    }
  }
}

/**
 * [config] is the nearest `prisma.config.ts` above the contract, the one that the server reads for it.
 * [isConfigLoadFailed] is `true` when the server could not load it.
 */
data class UnservedContract(val config: VirtualFile, val isConfigLoadFailed: Boolean)

/**
 * Returns the data of the banner for the contract [file] of the running [server], or `null` when the banner does not apply:
 * the server did not publish diagnostics yet, [file] is in the contract of its config, or no config is above [file].
 */
fun findUnservedContract(server: Prisma8LspClientDescriptor, file: VirtualFile): UnservedContract? {
  if (!server.isProjectLoaded || server.isMember(file)) return null
  val config = generateSequence(file.parent) { it.parent }.firstNotNullOfOrNull { it.findChild(PRISMA_8_CONFIG_NAME) } ?: return null
  return UnservedContract(config, server.isConfigLoadFailed(config))
}
