// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.libraries.nuxt.library

import com.intellij.javascript.nodejs.library.yarn.pnp.workspaceModel.createStorageFrom
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.backend.workspace.WorkspaceModel
import com.intellij.platform.workspace.storage.url.VirtualFileUrl

/** Syncs the [NuxtFolderEntity] items at the project start, see [NuxtFolderManager.syncEntities]. */
internal class NuxtFolderLibraryStartupActivity : ProjectActivity {
  override suspend fun execute(project: Project) {
    NuxtFolderManager.serviceAsync(project).syncEntities()
  }
}

internal class NuxtFolderModelSynchronizer internal constructor(
  private val workspaceModel: WorkspaceModel,
  private val nuxtFolderManager: NuxtFolderManager,
) {

  /** Makes the [NuxtFolderEntity] items of the workspace model match [nuxtFolders]. */
  suspend fun sync(nuxtFolders: List<VirtualFile>) {
    val actualEntities: List<NuxtFolderEntityBuilder> = buildActualEntities(nuxtFolders)
    val workspaceModelEntities: List<NuxtFolderEntity> = getWorkspaceModelEntities()
    if (areEntitiesOutdated(actualEntities, workspaceModelEntities)) {
      LOG.info("Syncing outdated .nuxt/ workspace model (old count: ${workspaceModelEntities.size}, new count: ${actualEntities.size})")
      updateEntities(actualEntities)
    }
  }

  private suspend fun buildActualEntities(nuxtFolders: List<VirtualFile>): List<NuxtFolderEntityBuilder> {
    val libraries = nuxtFolders.map {
      NuxtFolderReadyLibrary.create(it)
    }
    return libraries.map {
      NuxtFolderManager.createEntity(it, workspaceModel.getVirtualFileUrlManager())
    }
  }

  private fun areEntitiesOutdated(
    actualEntities: List<NuxtFolderEntityBuilder>,
    workspaceModelEntities: List<NuxtFolderEntity>,
  ): Boolean {
    if (workspaceModelEntities.size != actualEntities.size) return true
    val wrappedWorkspaceModelEntities = workspaceModelEntities.mapTo(HashSet()) { NuxtFolderEntityWrapper(it) }
    val wrappedActualEntities = actualEntities.mapTo(HashSet()) { NuxtFolderEntityWrapper(it) }
    return wrappedWorkspaceModelEntities != wrappedActualEntities
  }

  private fun getWorkspaceModelEntities(): List<NuxtFolderEntity> {
    return workspaceModel.currentSnapshot.entities(NuxtFolderEntity::class.java).toList()
  }

  private suspend fun updateEntities(actualEntities: List<NuxtFolderEntityBuilder>) {
    val entitiesStorage = createStorageFrom(actualEntities)
    nuxtFolderManager.updateWorkspaceModel("sync outdated .nuxt/") { _, storage ->
      storage.replaceBySource({ it === NuxtFolderEntity.MyEntitySource }, entitiesStorage)
    }
  }
}

private class NuxtFolderEntityWrapper(
  entity: Any,
) {
  private val nuxtFolderUrl: VirtualFileUrl = (entity as? NuxtFolderEntity)?.nuxtFolderUrl
                                              ?: (entity as NuxtFolderEntityBuilder).nuxtFolderUrl
  private val libraryFileUrls: Set<VirtualFileUrl> = (entity as? NuxtFolderEntity)?.libraryFileUrls?.toHashSet()
                                                     ?: (entity as NuxtFolderEntityBuilder).libraryFileUrls.toHashSet()

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false

    other as NuxtFolderEntityWrapper

    return nuxtFolderUrl == other.nuxtFolderUrl && libraryFileUrls == other.libraryFileUrls
  }

  override fun hashCode(): Int {
    var result = nuxtFolderUrl.hashCode()
    result = 31 * result + libraryFileUrls.hashCode()
    return result
  }
}
