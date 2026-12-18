// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.libraries.nuxt.library

import com.intellij.lang.javascript.library.JSLibraryUtil
import com.intellij.lang.javascript.psi.util.JSProjectUtil
import com.intellij.lang.javascript.technology.JSTechnology
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.StoragePathMacros
import com.intellij.openapi.components.service
import com.intellij.openapi.components.serviceAsync
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.extensions.TechnologyFilter
import com.intellij.openapi.extensions.TechnologyFilterListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vfs.AsyncFileListener
import com.intellij.openapi.vfs.AsyncFileListener.ChangeApplier
import com.intellij.openapi.vfs.StandardFileSystems
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.events.VFileCreateEvent
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.platform.backend.workspace.WorkspaceModel
import com.intellij.platform.backend.workspace.findEntitiesByVirtualFile
import com.intellij.platform.backend.workspace.toVirtualFileUrl
import com.intellij.platform.backend.workspace.workspaceModel
import com.intellij.platform.workspace.storage.MutableEntityStorage
import com.intellij.platform.workspace.storage.url.VirtualFileUrlManager
import com.intellij.util.containers.nullize
import com.intellij.util.xmlb.annotations.XCollection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.annotations.TestOnly
import org.jetbrains.vuejs.libraries.nuxt.NUXT_OUTPUT_FOLDER
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Keeps the `.nuxt` folders of [project] and their [NuxtFolderEntity] items.
 *
 * The items follow the `javascript` technology of [project], see [JSTechnology].
 * A project without the technology has no item. The folders stay, so an enable of the technology adds their items again.
 * Each listener and each coroutine of the manager ends with the manager, also when the Vue plugin unloads.
 */
@Service(Service.Level.PROJECT)
@State(name = "DotNuxtFolderManager", storages = [Storage(StoragePathMacros.CACHE_FILE)])
internal class NuxtFolderManager(
  private val project: Project,
  internal val coroutineScope: CoroutineScope,
) : PersistentStateComponent<NuxtFolderManagerState>, Disposable {
  private val folders = ConcurrentHashMap.newKeySet<VirtualFile>()
  val nuxtFolders: List<VirtualFile>
    get() = folders.filter { it.isValid }

  private val nextUpdateId: AtomicInteger = AtomicInteger()
  private val updatesInProgress: MutableSet<String> = ConcurrentHashMap.newKeySet()
  private val libraryUpdateLimit: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)
  private val libraryUpdateJobs: MutableMap<VirtualFile, Job> = HashMap()
  private val entitySyncLock: Mutex = Mutex()

  /** The state of the `javascript` technology at the last change event. It is null before the first event. */
  private val lastJavaScriptState: AtomicReference<Boolean?> = AtomicReference(null)

  init {
    VirtualFileManager.getInstance().addAsyncFileListener(NuxtFileListener(), this)
    // Not JSTechnology.onEachState: it collects in the scope of the JavaScript plugin, so it would keep this manager after a Vue unload
    ApplicationManager.getApplication().messageBus.connect(coroutineScope)
      .subscribe(TechnologyFilter.TOPIC, TechnologyFilterListener { changedProject ->
        if (changedProject === project) {
          onTechnologyChanged()
        }
      })
  }

  /**
   * The topic tells about a change of each technology of [project].
   * Only a change of the `javascript` technology starts a sync, because a sync reads each `.nuxt` folder again.
   */
  private fun onTechnologyChanged() {
    val enabled = JSTechnology.isEnabled(project)
    if (lastJavaScriptState.getAndSet(enabled) != enabled) {
      coroutineScope.launch { syncEntities() }
    }
  }

  override fun getState(): NuxtFolderManagerState {
    return NuxtFolderManagerState(folders.map { folder -> folder.path })
  }

  override fun loadState(state: NuxtFolderManagerState) {
    setFolders(state.folders.mapNotNull {
      StandardFileSystems.local().findFileByPath(it)?.takeIf { file ->
        isAccepted(file, false)
      }
    })
  }

  internal fun setFolders(newFolders: List<VirtualFile>) {
    folders.clear()
    folders.addAll(newFolders)
  }

  private fun isAccepted(nuxtFolder: VirtualFile, asNewFolder: Boolean): Boolean {
    if (nuxtFolder.isValid && isNuxtFolder(nuxtFolder)) {
      return if (asNewFolder) {
        val projectFileIndex = ProjectFileIndex.getInstance(project)
        ReadAction.compute<Boolean, Throwable> { projectFileIndex.isInContent(nuxtFolder) }
      }
      else {
        ReadAction.compute<Boolean, Throwable> { JSLibraryUtil.isInProjectAndOutsideOfLibraryRoots(project, nuxtFolder) }
      }
    }
    return false
  }

  fun addIfMissing(nuxtFolder: VirtualFile) {
    // The scan after an enable of the technology finds the folder again
    if (!JSTechnology.isEnabled(project)) return
    if (!folders.contains(nuxtFolder) && isAccepted(nuxtFolder, true) && folders.add(nuxtFolder)) {
      LOG.info("Added .nuxt/ folder (${nuxtFolder.path}), total folders: ${folders.size}")
      coroutineScope.launch {
        excludeFolder(nuxtFolder)
        scheduleLibraryUpdate(nuxtFolder)
      }
    }
  }

  /**
   * Makes the [NuxtFolderEntity] items match the `.nuxt` folders and the `javascript` technology of [project].
   * Without the technology, it removes each item. A change of the technology calls it again.
   */
  internal suspend fun syncEntities() {
    entitySyncLock.withLock {
      val nuxtFolders = if (JSTechnology.isEnabled(project)) nuxtFolders else emptyList()
      NuxtFolderModelSynchronizer(project.serviceAsync<WorkspaceModel>(), this).sync(nuxtFolders)
    }
  }

  /**
   * Update the Workspace Model asynchronously.
   *
   * In tests, use `waitCoroutinesBlocking(getDotNuxtFolderManagerCoroutineScope(project))`
   * to wait for the Workspace Model update: in particular, it will wait for the
   * [WorkspaceFileIndex][com.intellij.workspaceModel.core.fileIndex.WorkspaceFileIndex] to be updated,
   * but not for the file index, use `IndexingTestUtil.waitUntilIndexesAreReady(project)` for that.
   */
  internal suspend fun updateWorkspaceModel(description: String, action: (WorkspaceModel, MutableEntityStorage) -> Unit) {
    val update = "#${nextUpdateId.incrementAndGet()}: $description"
    updatesInProgress.add(update)
    LOG.debug { "Starting workspace model update: '$update', total updates running (${updatesInProgress.size}): $updatesInProgress" }
    val workspaceModel = project.workspaceModel
    workspaceModel.update(description) { storage ->
      action(workspaceModel, storage)
      updatesInProgress.remove(update)
      LOG.debug { "Finished workspace model update: '$update', total updates running: ${updatesInProgress.size}" }
    }
  }

  private suspend fun excludeFolder(nuxtFolder: VirtualFile) {
    addOrUpdateEntity("Exclude .nuxt/ for " + nuxtFolder.path, NuxtFolderNotReadyLibrary(nuxtFolder))
  }

  private suspend fun addOrUpdateLibraryEntity(nuxtFolder: VirtualFile) {
    val library = NuxtFolderReadyLibrary.create(nuxtFolder)
    addOrUpdateEntity("Include library files from .nuxt/ for " + nuxtFolder.path, library)
  }

  private fun scheduleLibraryUpdate(nuxtFolder: VirtualFile) {
    val job = synchronized(libraryUpdateJobs) {
      // synchronize to ensure that no multiple jobs are scheduled concurrently for the same `nuxtFolder`
      libraryUpdateJobs[nuxtFolder]?.cancel()
      coroutineScope.launch(libraryUpdateLimit) {
        addOrUpdateLibraryEntity(nuxtFolder)
      }.also {
        libraryUpdateJobs[nuxtFolder] = it
      }
    }
    job.invokeOnCompletion {
      synchronized(libraryUpdateJobs) {
        libraryUpdateJobs.remove(nuxtFolder, job)
      }
    }
  }

  private suspend fun addOrUpdateEntity(description: String, library: NuxtFolderLibrary) {
    updateWorkspaceModel(description) { workspaceModel, storage ->
      // The model applies one update at a time. So after a disable, this update cannot add an item again that the sync removed.
      if (!JSTechnology.isEnabled(project)) return@updateWorkspaceModel
      val virtualFileUrlManager = workspaceModel.getVirtualFileUrlManager()
      val nuxtFolderUrl = library.nuxtFolder.toVirtualFileUrl(virtualFileUrlManager)
      val entities = storage.getVirtualFileUrlIndex().findEntitiesByVirtualFile(library.nuxtFolder, virtualFileUrlManager)
        .filter { it is NuxtFolderEntity && it.nuxtFolderUrl == nuxtFolderUrl }.toList()
      entities.forEach(storage::removeEntity)
      storage.addEntity(createEntity(library, virtualFileUrlManager))
    }
  }

  override fun dispose() {}

  companion object {
    fun getInstance(project: Project): NuxtFolderManager = project.service<NuxtFolderManager>()
    suspend fun serviceAsync(project: Project): NuxtFolderManager = project.serviceAsync<NuxtFolderManager>()

    private fun isNuxtFolder(file: VirtualFile): Boolean = file.isDirectory && file.name == NUXT_OUTPUT_FOLDER

    internal fun createEntity(library: NuxtFolderLibrary, virtualFileUrlManager: VirtualFileUrlManager): NuxtFolderEntityBuilder {
      val fileUrls = library.libraryFiles.map { it.toVirtualFileUrl(virtualFileUrlManager) }
      return NuxtFolderEntity(library.nuxtFolder.toVirtualFileUrl(virtualFileUrlManager), fileUrls, NuxtFolderEntity.MyEntitySource)
    }
  }

  private inner class NuxtFileListener : AsyncFileListener {
    override fun prepareChange(events: List<VFileEvent>): ChangeApplier? {
      if (!JSTechnology.isEnabled(project)) return null
      val relevantEvents = events.filter(::isRelevantEvent).nullize() ?: return null
      return object : ChangeApplier {
        override fun afterVfsChange() {
          for (event in relevantEvents) {
            when (event) {
              is VFileCreateEvent -> {
                findNuxtFolder(event.parent)?.let {
                  scheduleLibraryUpdate(it)
                }
              }
            }
          }
        }
      }
    }

    private fun findNuxtFolder(file: VirtualFile): VirtualFile? {
      return JSProjectUtil.traverseUpAndFindFirst(file) { if (folders.contains(it)) it else null }
    }

    private fun isRelevantEvent(event: VFileEvent): Boolean {
      when (event) {
        is VFileCreateEvent -> {
          return findNuxtFolder(event.parent) != null
        }
      }
      return false
    }
  }
}

internal class NuxtFolderManagerState @JvmOverloads constructor(
  @field:XCollection(propertyElementName = "nuxtFolders")
  @JvmField
  internal val folders: List<String> = listOf(),
)

internal val LOG: Logger = logger<NuxtFolderManager>()

/**
 * Reset [NuxtFolderManager] asynchronously in tests.
 * Workaround for the following limitations of light tests:
 * 1. No state reset for a project service implementing `PersistentStateComponent` at light test startup.
 * 2. No project startup activities are run at light test startup.
 *
 * Tests should await separately for its finish using `waitCoroutinesBlocking(getDotNuxtFolderManagerCoroutineScope(project))`.
 */
@TestOnly
fun resetDotNuxtFolderManager(project: Project) {
  NuxtFolderManager.getInstance(project).setFolders(emptyList())
  getDotNuxtFolderManagerCoroutineScope(project).launch {
    NuxtFolderManager.getInstance(project).syncEntities()
  }
}

@TestOnly
fun getDotNuxtFolderManagerCoroutineScope(project: Project): CoroutineScope = NuxtFolderManager.getInstance(project).coroutineScope
