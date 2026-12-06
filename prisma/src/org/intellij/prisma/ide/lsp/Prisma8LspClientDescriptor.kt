// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.lsp

import com.intellij.application.options.CodeStyle
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.execution.process.OSProcessHandler
import com.intellij.javascript.nodejs.execution.NodeTargetRun
import com.intellij.javascript.nodejs.execution.NodeTargetRunOptions
import com.intellij.javascript.nodejs.execution.withInvisibleProgress
import com.intellij.javascript.nodejs.interpreter.NodeJsInterpreterManager
import com.intellij.markdown.utils.convertMarkdownToHtml
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.BaseProjectDirectories.Companion.getBaseDirectories
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.NlsSafe
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.Lsp4jClient
import com.intellij.platform.lsp.api.LspServerListener
import com.intellij.platform.lsp.api.LspServerNotificationsHandler
import com.intellij.platform.lsp.api.ProjectWideLspClientDescriptor
import com.intellij.platform.lsp.api.customization.LspCodeLensCustomizer
import com.intellij.platform.lsp.api.customization.LspCodeLensDisabled
import com.intellij.platform.lsp.api.customization.LspCompletionCustomizer
import com.intellij.platform.lsp.api.customization.LspCompletionSupport
import com.intellij.platform.lsp.api.customization.LspCustomization
import com.intellij.platform.lsp.api.customization.LspDiagnosticsCustomizer
import com.intellij.platform.lsp.api.customization.LspDiagnosticsSupport
import com.intellij.platform.lsp.api.customization.LspDocumentHighlightsCustomizer
import com.intellij.platform.lsp.api.customization.LspDocumentHighlightsDisabled
import com.intellij.platform.lsp.api.customization.LspDocumentSymbolCustomizer
import com.intellij.platform.lsp.api.customization.LspDocumentSymbolDisabled
import com.intellij.platform.lsp.api.customization.LspFindReferencesCustomizer
import com.intellij.platform.lsp.api.customization.LspFindReferencesDisabled
import com.intellij.platform.lsp.api.customization.LspFindReferencesSupport
import com.intellij.platform.lsp.api.customization.LspFoldingRangeCustomizer
import com.intellij.platform.lsp.api.customization.LspFoldingRangeDisabled
import com.intellij.platform.lsp.api.customization.LspFormattingCustomizer
import com.intellij.platform.lsp.api.customization.LspFormattingSupport
import com.intellij.platform.lsp.api.customization.LspGoToDefinitionCustomizer
import com.intellij.platform.lsp.api.customization.LspGoToDefinitionDisabled
import com.intellij.platform.lsp.api.customization.LspGoToDefinitionSupport
import com.intellij.platform.lsp.api.customization.LspGoToTypeDefinitionCustomizer
import com.intellij.platform.lsp.api.customization.LspGoToTypeDefinitionDisabled
import com.intellij.platform.lsp.api.customization.LspInlayHintCustomizer
import com.intellij.platform.lsp.api.customization.LspInlayHintDisabled
import com.intellij.platform.lsp.api.customization.LspOptimizeImportsCustomizer
import com.intellij.platform.lsp.api.customization.LspOptimizeImportsDisabled
import com.intellij.platform.lsp.api.customization.LspRenameCustomizer
import com.intellij.platform.lsp.api.customization.LspRenameDisabled
import com.intellij.platform.lsp.api.customization.LspRenameSupport
import com.intellij.platform.lsp.api.customization.LspSelectionRangeCustomizer
import com.intellij.platform.lsp.api.customization.LspSelectionRangeDisabled
import com.intellij.platform.lsp.api.customization.LspSemanticTokensCustomizer
import com.intellij.platform.lsp.api.customization.LspSemanticTokensDisabled
import com.intellij.platform.lsp.util.messageIfStringOrEmpty
import com.intellij.psi.PsiFile
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.InitializeResult
import org.eclipse.lsp4j.PublishDiagnosticsParams
import org.eclipse.lsp4j.ServerCapabilities
import org.eclipse.lsp4j.jsonrpc.messages.Either
import org.intellij.prisma.PrismaBundle
import org.intellij.prisma.ide.formatter.settings.PrismaCodeStyleSettings
import org.intellij.prisma.lang.isPrismaContractFile
import java.net.URI
import java.net.URISyntaxException
import java.nio.file.FileSystemNotFoundException
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

private val LOG = logger<Prisma8LspClientDescriptor>()

/**
 * Starts `prisma lsp` from the CLI that the project installs in [cli], and serves the contracts whose nearest CLI is this one.
 * Each directory with an installed CLI gets its own server, because the packages of a monorepo can have different Prisma versions.
 *
 * The class extends the platform descriptor, not `JSNodeLspClientDescriptor`. A TypeScript descriptor sends each document change
 * through the command queue of the TypeScript service, later than a request that follows the change. The server then answers
 * the request for an old text, and the features of the platform, for example rename, apply the answer to the new text.
 */
class Prisma8LspClientDescriptor(project: Project, private val cli: Prisma8Cli.Installed)
  : ProjectWideLspClientDescriptor(project, presentableName(project, cli.directory)) {

  /** The run of the server process. It maps the paths of a remote interpreter. `null` before the start. */
  @Volatile
  private var nodeTarget: NodeTargetRun? = null

  /**
   * The features that the server offers. Empty until the server answers the `initialize` request.
   */
  @Volatile
  var servedFeatures: Set<Prisma8ServerFeature> = emptySet()
    private set

  private val servesNavigation: Boolean
    get() = Prisma8ServerFeature.NAVIGATION in servedFeatures

  /**
   * `true` after the first diagnostics of the server. The server publishes them when it has read `prisma.config.ts`,
   * so from then on a contract without diagnostics is not in the contract of the config.
   */
  @Volatile
  var isProjectLoaded: Boolean = false
    private set

  /** The CLI on the disk when the server process started, or `null` before the start and for a CLI outside the local disk. */
  @Volatile
  private var startedCliIdentity: Prisma8CliIdentity? = null

  /**
   * Returns `true` when the server started from a CLI that the project no longer has: a package manager updated or removed it,
   * or it updated a `@prisma` package next to it.
   * The server process still runs the old files, so only a restart gives the contracts the CLI of the project.
   * The function reads the disk. Call it on a background thread.
   */
  internal fun isCliChanged(): Boolean {
    val started = startedCliIdentity ?: return false
    return !cli.entry.isValid || readPrisma8CliIdentity(started.entry) != started
  }

  private val memberPaths: MutableSet<String> = ConcurrentHashMap.newKeySet()
  private val configLoadFailures: MutableMap<Path, String> = ConcurrentHashMap()

  /**
   * Returns `true` when the server has published diagnostics for [file], also an empty list.
   * The server publishes them for each file of `contract.source.inputs` that has the directive.
   * It gives empty answers for every other file.
   */
  fun isMember(file: VirtualFile): Boolean = file.path in memberPaths

  /**
   * Returns the error message of the server when it could not load [config], a `prisma.config.ts` file, or `null` in every other case.
   * No contract of a config with such an error is a member.
   */
  fun configLoadFailure(config: VirtualFile): String? {
    val path = config.fileSystem.getNioPath(config) ?: return null
    return configLoadFailures[path]
  }

  fun isConfigLoadFailed(config: VirtualFile): Boolean = configLoadFailure(config) != null

  /**
   * Records the diagnostics of the server for [file].
   * Returns `true` when [file] is a new member.
   */
  fun diagnosticsReceived(file: VirtualFile): Boolean = memberPaths.add(file.path)

  /**
   * Records a `textDocument/publishDiagnostics` notification of the server for [uri].
   * [configLoadFailure] is the message of the error of a failed config load, or `null` when the diagnostics hold no such error.
   * Returns `true` when the answer of [isProjectLoaded] or of [configLoadFailure] changes.
   * The function does no VFS work, because the listener thread of the protocol calls it.
   */
  fun diagnosticsPublished(uri: String, configLoadFailure: String?): Boolean {
    var changed = !isProjectLoaded
    isProjectLoaded = true
    val path = localPathOf(uri)
    if (path != null && path.fileName?.toString() == PRISMA_8_CONFIG_NAME) {
      val previous = if (configLoadFailure != null) configLoadFailures.put(path, configLoadFailure) else configLoadFailures.remove(path)
      changed = previous != configLoadFailure || changed
    }
    return changed
  }

  override fun isSupportedFile(file: VirtualFile): Boolean {
    if (!isPrismaContractFile(file)) return false
    val nearest = findPrisma8Cli(project, file) as? Prisma8Cli.Installed ?: return false
    return nearest.directory == cli.directory
  }

  override fun startServerProcess(): OSProcessHandler {
    val interpreter = NodeJsInterpreterManager.getInstance(project).interpreterOrThrow
    val target = NodeTargetRun(interpreter, project, null, NodeTargetRunOptions.of(false))
    val builder = target.commandLineBuilder
    // The CLI reads the toolchain version of the project from the working directory, and it stops when that version differs from its own.
    builder.setWorkingDirectory(target.path(cli.directory.path))
    builder.addParameter(target.path(cli.entry.path))
    builder.addParameter("lsp")
    builder.charset = Charsets.UTF_8

    // The identity is from before the start, so that a change of the package during the start still shows as a change.
    val identity = cli.entry.fileSystem.getNioPath(cli.entry)?.let(::readPrisma8CliIdentity)
    startedCliIdentity = identity
    LOG.info("Starting $presentableName LSP server from ${cli.entry.path}, version ${identity?.version}. " +
             "Node.js version ${interpreter.cachedVersion}")
    val process = withInvisibleProgress { target.startProcessEx() }
    nodeTarget = target
    return process.processHandler
  }

  override fun getFilePath(file: VirtualFile): String {
    val target = nodeTarget ?: return super.getFilePath(file)
    return try {
      target.convertLocalPathToTargetPath(file.path)
    }
    catch (e: IllegalArgumentException) {
      // A remote interpreter has no path for a file outside its upload roots.
      LOG.warn("Cannot convert the local path ${file.path} to a path of the Node.js interpreter: ${e.message}")
      super.getFilePath(file)
    }
  }

  override fun findLocalFileByPath(path: String): VirtualFile? {
    val target = nodeTarget ?: return super.findLocalFileByPath(path)
    val localPath = try {
      target.convertTargetPathToLocalPath(path)
    }
    catch (e: IllegalArgumentException) {
      LOG.warn("Cannot convert the path $path of the Node.js interpreter to a local path: ${e.message}")
      path
    }
    return super.findLocalFileByPath(localPath)
  }

  /**
   * Gives each `textDocument/publishDiagnostics` notification to [Prisma8ServerState] before the platform handles it.
   * The platform tells its listeners only about a file with a loaded document, and `prisma.config.ts` often has none.
   */
  override fun createLsp4jClient(handler: LspServerNotificationsHandler): Lsp4jClient =
    Lsp4jClient(object : LspServerNotificationsHandler by handler {
      override fun publishDiagnostics(params: PublishDiagnosticsParams) {
        if (project.isDisposed) return
        Prisma8ServerState.getInstance(project).diagnosticsPublished(this@Prisma8LspClientDescriptor, params)
        handler.publishDiagnostics(params)
      }
    })

  override val lspServerListener: LspServerListener = object : LspServerListener {
    override fun serverInitialized(params: InitializeResult) {
      servedFeatures = servedFeatures(params.capabilities)
      Prisma8ServerState.getInstance(project).serverChanged()
    }
  }

  override val lspCustomization: LspCustomization = object : LspCustomization() {
    private val goToDefinition = LspGoToDefinitionSupport()
    private val findReferences = LspFindReferencesSupport()
    private val rename = object : LspRenameSupport() {
      override fun shouldRunRename(psiFile: PsiFile): Boolean = psiFile.virtualFile?.let(::isMember) == true
    }

    override val goToDefinitionCustomizer: LspGoToDefinitionCustomizer
      get() = if (servesNavigation) goToDefinition else LspGoToDefinitionDisabled
    override val findReferencesCustomizer: LspFindReferencesCustomizer
      get() = if (servesNavigation) findReferences else LspFindReferencesDisabled
    override val renameCustomizer: LspRenameCustomizer
      get() = if (servesNavigation) rename else LspRenameDisabled

    override val completionCustomizer: LspCompletionCustomizer = object : LspCompletionSupport() {
      override fun shouldRunCodeCompletion(parameters: CompletionParameters): Boolean =
        parameters.originalFile.virtualFile?.let(::isMember) == true
    }

    // The IDE highlights, folds, and shows the structure of a contract itself. The server has no data for the other features.
    override val semanticTokensCustomizer: LspSemanticTokensCustomizer = LspSemanticTokensDisabled
    override val foldingRangeCustomizer: LspFoldingRangeCustomizer = LspFoldingRangeDisabled
    override val documentSymbolCustomizer: LspDocumentSymbolCustomizer = LspDocumentSymbolDisabled
    override val goToTypeDefinitionCustomizer: LspGoToTypeDefinitionCustomizer = LspGoToTypeDefinitionDisabled
    override val optimizeImportsCustomizer: LspOptimizeImportsCustomizer = LspOptimizeImportsDisabled
    override val inlayHintCustomizer: LspInlayHintCustomizer = LspInlayHintDisabled
    override val documentHighlightsCustomizer: LspDocumentHighlightsCustomizer = LspDocumentHighlightsDisabled
    override val selectionRangeCustomizer: LspSelectionRangeCustomizer = LspSelectionRangeDisabled
    override val codeLensCustomizer: LspCodeLensCustomizer = LspCodeLensDisabled

    override val diagnosticsCustomizer: LspDiagnosticsCustomizer = object : LspDiagnosticsSupport() {
      override fun getTooltip(diagnostic: Diagnostic): @NlsSafe String = convertMarkdownToHtml(diagnostic.messageIfStringOrEmpty)
    }

    override val formattingCustomizer: LspFormattingCustomizer = object : LspFormattingSupport() {
      override fun shouldFormatThisFileExclusivelyByServer(
        file: VirtualFile,
        ideCanFormatThisFileItself: Boolean,
        serverExplicitlyWantsToFormatThisFile: Boolean,
      ): Boolean {
        // The server returns no edits for a file outside the contract of the config. The native formatter formats it.
        if (!isSupportedFile(file) || !isMember(file)) return false
        return CodeStyle.getSettings(project).getCustomSettings(PrismaCodeStyleSettings::class.java).RUN_PRISMA_FMT_ON_REFORMAT
      }
    }
  }
}

/**
 * The name of the server in the UI. The platform also uses it to tell the servers of one project apart,
 * so a server outside the project root has its directory in the name.
 */
private fun presentableName(project: Project, cliDirectory: VirtualFile): @NlsSafe String {
  val location = project.getBaseDirectories().firstNotNullOfOrNull { VfsUtilCore.getRelativePath(cliDirectory, it) }
  if (location == null) return PrismaBundle.message("prisma.lsp.prisma8.name.in.directory", cliDirectory.presentableUrl)
  if (location.isEmpty()) return PrismaBundle.message("prisma.lsp.prisma8.name")
  return PrismaBundle.message("prisma.lsp.prisma8.name.in.directory", location)
}

/**
 * Go to definition, find usages, and rename work on the same declarations and references, so they change their source together.
 * A server that lacks one of them leaves all three to the IDE. The server has rename since Prisma 8.0.0-rc.28.
 */
private fun servedFeatures(capabilities: ServerCapabilities): Set<Prisma8ServerFeature> = buildSet {
  add(Prisma8ServerFeature.DIAGNOSTICS)
  if (capabilities.completionProvider != null) add(Prisma8ServerFeature.COMPLETION)
  if (capabilities.hoverProvider.isOn()) add(Prisma8ServerFeature.HOVER)
  if (capabilities.definitionProvider.isOn() && capabilities.referencesProvider.isOn() && capabilities.renameProvider.isOn()) {
    add(Prisma8ServerFeature.NAVIGATION)
  }
}

/**
 * Returns the path of the local file [uri], or `null` when [uri] is no such URI.
 */
private fun localPathOf(uri: String): Path? = try {
  Path.of(URI(uri))
}
catch (_: IllegalArgumentException) {
  null
}
catch (_: URISyntaxException) {
  null
}
catch (_: FileSystemNotFoundException) {
  null
}

private fun Either<Boolean, *>?.isOn(): Boolean = this != null && (isRight || left == true)
