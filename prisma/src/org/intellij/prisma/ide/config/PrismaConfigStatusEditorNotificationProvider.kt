// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.config

import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.javascript.nodejs.PackageJsonData
import com.intellij.lang.javascript.buildTools.npm.PackageJsonUtil
import com.intellij.lang.javascript.modules.InstallNodeModuleAddToDevDependenciesQuickFix
import com.intellij.lang.javascript.modules.InstallNodeModuleQuickFix
import com.intellij.lang.javascript.modules.InstallNodeModuleQuickFix.ModuleElement
import com.intellij.lang.javascript.modules.RunNpmUpdateQuickFix
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.fileTypes.PlainTextLanguage
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.NlsSafe
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiManager
import com.intellij.ui.EditorNotificationPanel
import com.intellij.ui.EditorNotificationProvider
import com.intellij.ui.EditorNotifications
import com.intellij.util.CommonProcessors
import com.intellij.util.ExceptionUtil
import icons.PrismaIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.intellij.prisma.PrismaBundle
import org.intellij.prisma.ide.lsp.Prisma8ServerState
import org.intellij.prisma.ide.lsp.findUnservedContract
import org.intellij.prisma.ide.lsp.isPrisma8LspEnabled
import org.intellij.prisma.ide.lsp.logBannerChange
import org.intellij.prisma.ide.lsp.restartPrismaServerAsync
import org.intellij.prisma.lang.PrismaCoroutineScope
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.isPrismaContractFile
import org.jetbrains.annotations.Nls
import java.util.function.Function
import javax.swing.JComponent
import kotlin.time.Duration.Companion.seconds

private val LOG = logger<PrismaConfigStatusEditorNotificationProvider>()
private val LOGGED_BANNER: Key<String> = Key.create("prisma.config.status.banner.logged")

private const val MAX_CAUSE_LENGTH = 150
private const val TSX_PACKAGE_NAME = "tsx"

/**
 * Shows the error of a Prisma config that did not load.
 * The banner is in the editor of the config, and in the editor of each schema and contract that uses the config.
 */
class PrismaConfigStatusEditorNotificationProvider : EditorNotificationProvider, DumbAware {
  override fun collectNotificationData(project: Project, file: VirtualFile): Function<in FileEditor, out JComponent?>? {
    val failure = findPrismaConfigFailure(project, file)
    LOG.logBannerChange(file, LOGGED_BANNER, failure?.let {
      "Showing the banner of a Prisma config that did not load in ${file.path}: ${it.config.path}, ${it.source}, ${it.cause}"
    })
    if (failure == null) return null

    val packageJsonFiles = if (failure.isTsxMissing) findPackageJsonFiles(project, failure.config) else emptyList()
    val isTsxDeclared = packageJsonFiles.any { PackageJsonData.getOrCreate(it).isDependencyOfAnyType(TSX_PACKAGE_NAME) }
    return Function { fileEditor -> createPanel(project, file, fileEditor, failure, packageJsonFiles, isTsxDeclared) }
  }

  private fun createPanel(
    project: Project,
    file: VirtualFile,
    fileEditor: FileEditor,
    failure: PrismaConfigFailure,
    packageJsonFiles: Collection<VirtualFile>,
    isTsxDeclared: Boolean,
  ): EditorNotificationPanel {
    val panel = EditorNotificationPanel(fileEditor, EditorNotificationPanel.Status.Error)
    panel.icon(PrismaIcons.Prisma)
    val cause = StringUtil.shortenTextWithEllipsis(failure.cause, MAX_CAUSE_LENGTH, 0)
    panel.text = if (file == failure.config) PrismaBundle.message("prisma.config.error.editor.title", cause)
    else PrismaBundle.message("prisma.config.error.editor.title.in.file", failure.config.name, cause)

    if (failure.isTsxMissing) addTsxFixes(panel, project, file, fileEditor, failure, packageJsonFiles, isTsxDeclared)

    val details = failure.details
    if (details != null) {
      panel.createActionLabel(PrismaBundle.message("prisma.config.error.show.details.action"), {
        val detailsFile = PsiFileFactory.getInstance(project).createFileFromText("config-error.txt", PlainTextLanguage.INSTANCE, details)
        OpenFileDescriptor(project, detailsFile.virtualFile).navigate(true)
      }, false)
    }

    if (file != failure.config) {
      panel.createActionLabel(PrismaBundle.message("prisma.lsp.prisma8.open.config", failure.config.name), {
        OpenFileDescriptor(project, failure.config).navigate(true)
      }, false)
    }

    panel.createActionLabel(PrismaBundle.message("prisma.config.reload"), { reload(project, failure) }, false)
    return panel
  }

  private fun addTsxFixes(
    panel: EditorNotificationPanel,
    project: Project,
    file: VirtualFile,
    fileEditor: FileEditor,
    failure: PrismaConfigFailure,
    packageJsonFiles: Collection<VirtualFile>,
    isTsxDeclared: Boolean,
  ) {
    val editor = (fileEditor as? TextEditor)?.editor ?: return
    val psiFile = PsiManager.getInstance(project).findFile(file) ?: return
    val module = object : ModuleElement {
      override fun getModuleName() = TSX_PACKAGE_NAME
      override fun getProject() = project
    }
    for (fix in getFixesForNotInstalledModule(module, packageJsonFiles, isTsxDeclared)) {
      panel.createActionLabel(fix.text) {
        fix.invoke(project, editor, psiFile)
        PrismaCoroutineScope.get(project).launch {
          val configManager = PrismaConfigManager.getInstanceAsync(project)
          configManager.invalidate(failure.config)
          EditorNotifications.getInstance(project).updateAllNotifications()
          delay(5.seconds) // wait for installation to complete
          configManager.getConfigForFile(failure.config)
        }
      }
    }
  }

  private fun reload(project: Project, failure: PrismaConfigFailure) {
    when (failure.source) {
      PrismaConfigFailure.Source.IDE -> PrismaCoroutineScope.get(project).launch {
        PrismaConfigManager.getInstanceAsync(project).invalidateAndReload(failure.config)
        EditorNotifications.getInstance(project).updateAllNotifications()
      }
      // A new server loads the config again.
      PrismaConfigFailure.Source.SERVER -> restartPrismaServerAsync(project)
    }
  }

  private fun findPackageJsonFiles(project: Project, config: VirtualFile): Collection<VirtualFile> {
    val processor = CommonProcessors.CollectProcessor<VirtualFile>()
    PackageJsonUtil.processUpPackageJsonFiles(project, config, processor)
    return processor.results
  }

  private fun getFixesForNotInstalledModule(
    moduleElement: ModuleElement,
    packageJsonFiles: Collection<VirtualFile>,
    inPackageJson: Boolean,
  ): List<IntentionAction> {
    val fixes = mutableListOf<IntentionAction>()
    if (inPackageJson) {
      if (!packageJsonFiles.isEmpty()) {
        fixes.add(RunNpmUpdateQuickFix(moduleElement, packageJsonFiles))
      }
    }
    else {
      fixes.add(InstallNodeModuleQuickFix(moduleElement, packageJsonFiles))
      fixes.add(InstallNodeModuleAddToDevDependenciesQuickFix(moduleElement, packageJsonFiles))
    }
    return fixes
  }
}

/**
 * A config that did not load.
 * [cause] is one line for the banner. [details] is the full text of the error, or `null` when [cause] holds all of it.
 */
data class PrismaConfigFailure(
  val config: VirtualFile,
  val cause: @Nls String,
  val details: @NlsSafe String?,
  val source: Source,
  val isTsxMissing: Boolean = false,
) {
  /** The party that loads the config: the IDE evaluates a Prisma 7 config, and the Prisma 8 language server loads a Prisma 8 one. */
  enum class Source { IDE, SERVER }
}

/**
 * Returns the failure of the config that [file] uses, or `null` when the config loaded or [file] uses none.
 * [file] is a config, a schema, or a contract.
 */
fun findPrismaConfigFailure(project: Project, file: VirtualFile): PrismaConfigFailure? {
  val isConfig = PrismaConfig.isPrismaConfig(file)
  if (!isConfig && file.fileType != PrismaFileType) return null

  val configManager = PrismaConfigManager.getInstance(project)
  val config = if (isConfig) file else configManager.findConfigFile(file)
  val evaluationError = config?.let(configManager::getEvaluationError)
  if (evaluationError != null) return evaluationFailure(config, evaluationError)

  if (!isPrisma8LspEnabled()) return null
  val serverState = Prisma8ServerState.getInstance(project)
  if (isConfig) return serverState.configLoadFailure(file)?.let { serverFailure(file, it) }
  if (!isPrismaContractFile(file)) return null
  val server = serverState.runningServerFor(file) ?: return null
  val serverConfig = findUnservedContract(server, file)?.config ?: return null
  return server.configLoadFailure(serverConfig)?.let { serverFailure(serverConfig, it) }
}

/**
 * The failure of [config] that the Prisma 8 language server reports with [message].
 */
fun serverFailure(config: VirtualFile, message: @NlsSafe String): PrismaConfigFailure {
  val text = message.trim()
  val firstLine = text.lineSequence().firstOrNull().orEmpty().trim()
  val cause = firstLine.ifEmpty { PrismaBundle.message("prisma.config.evaluation.error") }
  val details = text.takeIf { it != firstLine || firstLine.length > MAX_CAUSE_LENGTH }
  return PrismaConfigFailure(config, cause, details, PrismaConfigFailure.Source.SERVER)
}

private fun evaluationFailure(config: VirtualFile, throwable: Throwable): PrismaConfigFailure {
  val errorType = PrismaConfigErrorType.match(throwable)
  val cause = when (errorType) {
    PrismaConfigErrorType.MISSING_ENVIRONMENT -> {
      val envVariable = PrismaConfigErrorType.MISSING_ENVIRONMENT.extractVariable(throwable)
      if (!envVariable.isNullOrBlank()) PrismaBundle.message("prisma.config.missing.environment.variable", envVariable)
      else PrismaBundle.message("prisma.config.missing.environment.variables")
    }
    PrismaConfigErrorType.TSX_PACKAGE_MISSING -> PrismaBundle.message("prisma.config.missing.tsx.package")
    null -> PrismaBundle.message("prisma.config.evaluation.error")
  }
  val details = throwable.cause?.let(ExceptionUtil::getThrowableText)
  return PrismaConfigFailure(config, cause, details, PrismaConfigFailure.Source.IDE, errorType == PrismaConfigErrorType.TSX_PACKAGE_MISSING)
}
