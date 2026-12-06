// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.lsp

import com.intellij.ide.util.PropertiesComponent
import com.intellij.javascript.nodejs.PackageJsonData
import com.intellij.lang.javascript.buildTools.npm.PackageJsonUtil
import com.intellij.lang.javascript.modules.InstallNodeModuleAddToDevDependenciesQuickFix
import com.intellij.lang.javascript.modules.InstallNodeModuleQuickFix
import com.intellij.lang.javascript.modules.RunNpmUpdateQuickFix
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.ui.EditorNotificationPanel
import com.intellij.ui.EditorNotificationProvider
import com.intellij.ui.EditorNotifications
import icons.PrismaIcons
import org.intellij.prisma.PrismaBundle
import org.intellij.prisma.lang.isPrismaContractFile
import java.util.function.Function
import javax.swing.JComponent

private const val DISMISSED_KEY = "prisma.lsp.prisma8.cli.banner.dismissed"

private val LOG = logger<Prisma8CliEditorNotificationProvider>()
private val LOGGED_BANNER: Key<String> = Key.create("prisma.lsp.prisma8.cli.banner.logged")

/**
 * Suggests the install of the Prisma CLI in the editor of a contract whose project has no `prisma` package above the file.
 * The Prisma 8 language server runs only from the CLI of the project, so the IDE cannot download it.
 * An older `prisma` package gets no banner: an upgrade to Prisma 8 is a decision of the user.
 */
class Prisma8CliEditorNotificationProvider : EditorNotificationProvider, DumbAware {
  override fun collectNotificationData(project: Project, file: VirtualFile): Function<in FileEditor, out JComponent?>? {
    val missing = findMissingPrisma8Cli(project, file)
    LOG.logBannerChange(file, LOGGED_BANNER, missing?.let {
      "Showing the banner of a missing Prisma CLI in ${file.path}: no node_modules/prisma is above the file, " +
      "${it.packageJson.path} ${if (it.isDeclared) "declares" else "does not declare"} the prisma package"
    })
    if (missing == null) return null
    return Function { fileEditor -> createPanel(project, file, fileEditor, missing) }
  }

  private fun createPanel(
    project: Project,
    file: VirtualFile,
    fileEditor: FileEditor,
    missing: MissingPrisma8Cli,
  ): EditorNotificationPanel {
    val panel = EditorNotificationPanel(fileEditor, EditorNotificationPanel.Status.Warning)
    panel.icon(PrismaIcons.Prisma)
    panel.text = if (missing.isDeclared) PrismaBundle.message("prisma.lsp.prisma8.cli.not.installed")
    else PrismaBundle.message("prisma.lsp.prisma8.cli.not.declared")

    val fix = createInstallFix(project, missing)
    panel.createActionLabel(fix.text) {
      val editor = (fileEditor as? TextEditor)?.editor
      val psiFile = PsiManager.getInstance(project).findFile(file)
      if (editor != null && psiFile != null) fix.invoke(project, editor, psiFile)
    }
    panel.createActionLabel(PrismaBundle.message("prisma.lsp.prisma8.cli.dismiss")) {
      setPrisma8CliBannerDismissed(project, true)
    }
    return panel
  }
}

/**
 * Writes [banner], the reason of a banner in the editor of [file], to the log. `null` means that the editor has no banner.
 * The platform asks for the banner of a file many times, so the function writes only a reason that differs from the last one.
 */
internal fun Logger.logBannerChange(file: VirtualFile, key: Key<String>, banner: String?) {
  if (file.getUserData(key) == banner) return
  file.putUserData(key, banner)
  if (banner != null) info(banner)
}

/**
 * Hides the banner in all contracts of [project], or shows it again.
 */
fun setPrisma8CliBannerDismissed(project: Project, dismissed: Boolean) {
  PropertiesComponent.getInstance(project).setValue(DISMISSED_KEY, dismissed)
  EditorNotifications.getInstance(project).updateAllNotifications()
}

/**
 * [packageJson] is the nearest `package.json` above the contract.
 * [isDeclared] is `true` when it lists `prisma` as a dependency of any type.
 */
data class MissingPrisma8Cli(val packageJson: VirtualFile, val isDeclared: Boolean)

/**
 * Returns the data of the banner for [file], or `null` when the banner does not apply:
 * the file is not a contract, the language server is off, the user dismissed the banner, a `prisma` package is installed,
 * or no `package.json` is above the file.
 */
fun findMissingPrisma8Cli(project: Project, file: VirtualFile): MissingPrisma8Cli? {
  if (!isPrisma8LspEnabled() || !isPrismaContractFile(file)) return null
  if (PrismaServiceSettings.getInstance(project).serviceMode != PrismaServiceMode.ENABLED) return null
  if (PropertiesComponent.getInstance(project).getBoolean(DISMISSED_KEY)) return null
  if (findPrisma8Cli(project, file) != Prisma8Cli.Missing) return null

  val packageJson = PackageJsonUtil.processUpPackageJsonFilesAndFindFirst(project, file) { it } ?: return null
  return MissingPrisma8Cli(packageJson, PackageJsonData.getOrCreate(packageJson).isDependencyOfAnyType(PRISMA_PACKAGE_NAME))
}

/**
 * A declared package needs the install of the project dependencies.
 * An undeclared one goes to `devDependencies`, as `prisma orm init` writes it.
 * Both fixes use the package manager of the project.
 */
fun createInstallFix(project: Project, missing: MissingPrisma8Cli): InstallNodeModuleQuickFix {
  val module = object : InstallNodeModuleQuickFix.ModuleElement {
    override fun getModuleName(): String = PRISMA_PACKAGE_NAME
    override fun getProject(): Project = project
  }
  val packageJsonFiles = listOf(missing.packageJson)
  if (missing.isDeclared) return RunNpmUpdateQuickFix(module, packageJsonFiles)
  return InstallNodeModuleAddToDevDependenciesQuickFix(module, packageJsonFiles)
    .setOnSuccessCallback { Prisma8ServerState.getInstance(project).cliChanged() }
}
