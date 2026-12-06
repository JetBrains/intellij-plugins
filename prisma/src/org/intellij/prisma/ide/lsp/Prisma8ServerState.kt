// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.lsp

import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer
import com.intellij.javascript.nodejs.library.nodeModulesDir.NodeModulesPackageJsonListener
import com.intellij.lang.javascript.buildTools.npm.PackageJsonUtil
import com.intellij.lang.javascript.modules.NodeModuleUtil
import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.SimpleModificationTracker
import com.intellij.openapi.util.io.NioFiles
import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.util.registry.RegistryValue
import com.intellij.openapi.util.registry.RegistryValueListener
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.platform.lsp.api.LspClientManagerListener
import com.intellij.platform.lsp.api.LspServerState
import com.intellij.platform.lsp.util.messageIfStringOrEmpty
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.ui.EditorNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.lsp4j.PublishDiagnosticsParams
import org.intellij.prisma.lang.prismaDialect
import org.intellij.prisma.lang.psi.PrismaFile
import org.jetbrains.annotations.TestOnly
import java.nio.file.Path
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val LOG = logger<Prisma8ServerState>()

private val MEMBERS_SETTLE_TIME = 500.milliseconds
private val CLI_SETTLE_TIME = 1.seconds

/**
 * A feature of a contract that the IDE takes only from the Prisma 8 language server while that server runs for the file.
 * The IDE supplies the feature itself in every other case.
 */
enum class Prisma8ServerFeature {
  COMPLETION,
  HOVER,

  /** Go to definition, find usages, and rename. The server supplies all three, or none of them. */
  NAVIGATION,

  /** The errors of the file. The native parser errors are hidden, so that a syntax error shows once. */
  DIAGNOSTICS,
}

/**
 * Returns `true` when a Prisma 8 language server runs for the file and offers [feature].
 * Then the native source of the feature must be off, or its results show twice.
 */
fun PsiFile.isServedByPrisma8Server(feature: Prisma8ServerFeature): Boolean {
  if (!isPrisma8LspEnabled()) return false
  val file = originalFile as? PrismaFile ?: return false
  val features = CachedValuesManager.getCachedValue(file) {
    val state = Prisma8ServerState.getInstance(file.project)
    CachedValueProvider.Result.create(state.servedFeatures(file), file, state)
  }
  return feature in features
}

/**
 * Tracks what decides the result of [isServedByPrisma8Server]: the state of the servers, the installed CLI, and the feature flag.
 * The modification count changes with each of them.
 */
@Service(Service.Level.PROJECT)
class Prisma8ServerState(
  private val project: Project,
  private val coroutineScope: CoroutineScope,
) : SimpleModificationTracker(), Disposable {
  @Volatile
  private var featuresInTests: Set<Prisma8ServerFeature>? = null

  // A burst of events needs one update. Each flow keeps one pending request and drops the others.
  private val memberChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
  private val cliChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

  init {
    coroutineScope.launch {
      // The server publishes the members one after the other, so the update waits until all of them are in.
      // Without the wait, a member can show the banner of a contract outside the config for a moment.
      @OptIn(FlowPreview::class)
      memberChanges.debounce(MEMBERS_SETTLE_TIME).collect { serverChanged() }
    }
    coroutineScope.launch {
      // A package manager changes many files, so the update waits until the changes stop.
      @OptIn(FlowPreview::class)
      cliChanges.debounce(CLI_SETTLE_TIME).collect { cliSettled() }
    }

    LspClientManager.getInstance(project).addListener(object : LspClientManagerListener {
      override fun serverStateChanged(lspClient: LspClient) {
        if (lspClient.descriptor is Prisma8LspClientDescriptor) serverChanged()
      }

      override fun clientRemoved(lspClient: LspClient) {
        if (lspClient.descriptor is Prisma8LspClientDescriptor) serverChanged()
      }

      override fun diagnosticsReceived(lspClient: LspClient, file: VirtualFile) {
        val descriptor = lspClient.descriptor as? Prisma8LspClientDescriptor ?: return
        if (descriptor.diagnosticsReceived(file)) serverChanged()
      }
    }, this)

    project.messageBus.connect(this).subscribe(VirtualFileManager.VFS_CHANGES, object : BulkFileListener {
      override fun after(events: List<VFileEvent>) {
        val paths = events.mapNotNull { if (it.fileSystem is LocalFileSystem) NioFiles.toPath(it.path) else null }
        if (paths.any(::changesInstalledCli)) cliChanged()
        // A new server reads the config again, so that its members are the contracts of the changed config.
        if (paths.any { it.fileName?.toString() == PRISMA_8_CONFIG_NAME }) restartPrismaServerAsync(project)
      }
    })

    // The VFS listener above gets the changes of the directories. This topic adds a change of `package.json` in an installed package.
    val packageListener = NodeModulesPackageJsonListener { packageName, _, _ ->
      if (packageName == PRISMA_PACKAGE_NAME || packageName.startsWith("$PRISMA_PACKAGE_SCOPE/")) cliChanged()
    }
    project.messageBus.connect(this).subscribe(NodeModulesPackageJsonListener.TOPIC, packageListener)

    Registry.get(PRISMA_8_LSP_REGISTRY_KEY).addListener(object : RegistryValueListener {
      override fun afterValueChanged(value: RegistryValue) {
        restartPrismaServerAsync(project)
        cliChanged()
      }
    }, this)
  }

  /**
   * A server started, stopped, reported its capabilities, or published the diagnostics of a new member.
   * The native features of its contracts turn off or on, and the banner of a contract without a server updates.
   */
  fun serverChanged() {
    incModificationCount()
    DaemonCodeAnalyzer.getInstance(project).restart("The state of a Prisma 8 language server changed")
    EditorNotifications.getInstance(project).updateAllNotifications()
  }

  /**
   * Handles a `textDocument/publishDiagnostics` notification of the server of [descriptor].
   * The function does no VFS work, because the listener thread of the protocol calls it.
   */
  internal fun diagnosticsPublished(descriptor: Prisma8LspClientDescriptor, params: PublishDiagnosticsParams) {
    val configLoadFailure = params.diagnostics.firstOrNull { it.code?.left == PRISMA_8_CONFIG_LOAD_FAILED_CODE }
      ?.messageIfStringOrEmpty
    if (!descriptor.diagnosticsPublished(params.uri, configLoadFailure)) return
    if (configLoadFailure != null) {
      LOG.info("The ${descriptor.presentableName} language server cannot load ${params.uri}: $configLoadFailure")
    }
    memberChanges.tryEmit(Unit)
  }

  /**
   * Returns the descriptor of the running Prisma 8 language server that has [file] among its supported files.
   * The file can still be outside the contract of the config, see [Prisma8LspClientDescriptor.isMember].
   */
  fun runningServerFor(file: VirtualFile): Prisma8LspClientDescriptor? {
    for (client in LspClientManager.getInstance(project).getClients(PrismaLspIntegrationProvider::class.java)) {
      val descriptor = client.descriptor as? Prisma8LspClientDescriptor ?: continue
      if (client.state == LspServerState.Running && descriptor.isSupportedFile(file)) return descriptor
    }
    return null
  }

  /**
   * Returns the error message of a running Prisma 8 language server that could not load [config], a `prisma.config.ts` file.
   * A server starts only when a contract opens, so a config without an open contract has no message.
   */
  fun configLoadFailure(config: VirtualFile): String? {
    for (client in LspClientManager.getInstance(project).getClients(PrismaLspIntegrationProvider::class.java)) {
      val descriptor = client.descriptor as? Prisma8LspClientDescriptor ?: continue
      if (client.state == LspServerState.Running) descriptor.configLoadFailure(config)?.let { return it }
    }
    return null
  }

  /**
   * The CLI of a contract can be another one now. When the changes stop, the banner of a missing CLI updates,
   * an open contract gets its server, and a server of an updated or a removed CLI restarts.
   */
  internal fun cliChanged() {
    incModificationCount()
    // A file listener calls this function inside a write action, so the update runs in a coroutine.
    cliChanges.tryEmit(Unit)
  }

  /**
   * Restarts the servers only when one of them started from a CLI that the disk no longer has.
   * An event without such a change, for example a saved `package.json`, restarts nothing.
   * The same holds for a server that stopped with an error: it starts again only after its CLI changes.
   */
  private suspend fun cliSettled() {
    EditorNotifications.getInstance(project).updateAllNotifications()
    val manager = LspClientManager.getInstance(project)
    val descriptors = manager.getClients(PrismaLspIntegrationProvider::class.java)
      .mapNotNull { it.descriptor as? Prisma8LspClientDescriptor }
    val changed = withContext(Dispatchers.IO) { descriptors.firstOrNull { it.isCliChanged() } }
    if (changed == null) {
      manager.startClientsIfNeeded(PrismaLspIntegrationProvider::class.java)
      return
    }
    // The platform stops the clients of a provider only together.
    LOG.info("The Prisma CLI of ${changed.presentableName} or a $PRISMA_PACKAGE_SCOPE package next to it changed on the disk. " +
             "Restarting the Prisma language servers")
    restartPrismaServerAsync(project)
  }

  internal fun servedFeatures(file: PrismaFile): Set<Prisma8ServerFeature> {
    if (!file.prismaDialect.usesPrisma8Server) return emptySet()
    featuresInTests?.let { return it }

    val virtualFile = file.virtualFile ?: return emptySet()
    val server = runningServerFor(virtualFile) ?: return emptySet()
    // The server gives empty answers for a file outside the contract of the config, so the IDE keeps the native features there.
    return if (server.isMember(virtualFile)) server.servedFeatures else emptySet()
  }

  /**
   * Makes each contract of the project behave as if a server with [features] runs for it, until [parentDisposable] is disposed.
   */
  @TestOnly
  fun setServedFeaturesInTests(features: Set<Prisma8ServerFeature>, parentDisposable: Disposable) {
    featuresInTests = features
    incModificationCount()
    Disposer.register(parentDisposable) {
      featuresInTests = null
      incModificationCount()
    }
  }

  override fun dispose() {
  }

  companion object {
    fun getInstance(project: Project): Prisma8ServerState = project.service()
  }
}

/**
 * Returns `true` for a path whose change can add or remove an installed Prisma CLI or a `@prisma` package,
 * or change what `package.json` declares.
 * A package manager creates `node_modules` as one directory, so the VFS reports no event for the files in it.
 */
private fun changesInstalledCli(path: Path): Boolean {
  val name = path.fileName?.toString() ?: return false
  if (name == PackageJsonUtil.FILE_NAME) {
    return path.none { it.toString() == NodeModuleUtil.NODE_MODULES } || path.parent?.parent?.let(::isPrismaScope) == true
  }
  return name == NodeModuleUtil.NODE_MODULES || PRISMA_PACKAGE_PATHS.any(path::endsWith) ||
         isPrismaScope(path) || path.parent?.let(::isPrismaScope) == true
}

/** Returns `true` for `node_modules/@prisma`, the directory of the packages that the CLI loads with the config. */
private fun isPrismaScope(path: Path): Boolean =
  path.fileName?.toString() == PRISMA_PACKAGE_SCOPE && path.parent?.fileName?.toString() == NodeModuleUtil.NODE_MODULES

/** `node_modules/prisma`, its `dist` directory, and the entry of the CLI in it. */
private val PRISMA_PACKAGE_PATHS: List<Path> = Path.of(NodeModuleUtil.NODE_MODULES, PRISMA_PACKAGE_NAME).let { packagePath ->
  listOf(packagePath, packagePath.resolve("dist"), packagePath.resolve("dist").resolve("prisma.js"))
}
