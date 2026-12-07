package org.jetbrains.idea.perforce.application

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.vcs.FilePath
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.containers.CollectionFactory
import com.intellij.vcsUtil.VcsUtil
import org.jetbrains.annotations.ApiStatus
import java.nio.file.InvalidPathException
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

private val LOG = logger<PerforceRefreshOperationTracker>()


@ApiStatus.Internal
class PerforceRefreshOperationTracker {
  private val lock = Any()
  private var paths: MutableSet<String>? = null

  fun start() {
    synchronized(lock) {
      paths = CollectionFactory.createFilePathSet()
    }
  }

  fun markOperation(changedPaths: Collection<String>) {
    synchronized(lock) {
      val current = paths ?: return
      for (path in changedPaths) {
        try {
          current.add(Path.of(path).invariantSeparatorsPathString)
        }
        catch (e: InvalidPathException) {
          LOG.warn("Cannot record the path: $path", e)
        }
      }
    }
  }

  fun isChanged(path: FilePath): Boolean = isChanged(path.path)

  fun isChanged(file: VirtualFile): Boolean = isChanged(file.path)

  private fun isChanged(path: String): Boolean {
    synchronized(lock) {
      val current = paths
      return !current.isNullOrEmpty() && current.contains(path)
    }
  }

  fun stop(): List<FilePath> {
    val recorded = synchronized(lock) {
      val current = paths
      paths = null
      current
    }
    return recorded?.map { VcsUtil.getFilePath(it, false) } ?: emptyList()
  }
}
