package org.angular2.cli

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.polySymbols.PolyContextName
import com.intellij.polySymbols.context.PolyContextProvider
import com.intellij.psi.util.CachedValueProvider
import org.angular2.Angular2Framework
import org.angular2.cli.config.AngularConfigProvider

class AngularCliContextProvider : PolyContextProvider {

  override fun getPossibleContextNames(): Set<PolyContextName> =
    setOf(Angular2Framework.ID)

  override fun getContextNames(project: Project, directory: VirtualFile): CachedValueProvider.Result<Map<PolyContextName, Int>> {
    val config = AngularConfigProvider.findAngularConfig(project, directory)
                 ?: return CachedValueProvider.Result.create(emptyMap(), VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS)
    val angularCliSourceDir = config.getProject(directory)?.sourceDir
                              ?: return CachedValueProvider.Result.create(emptyMap(), config.file,
                                                                          VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS)
    val depth = generateSequence(angularCliSourceDir) { it.parent }
      .takeWhile { it != angularCliSourceDir }
      .count()
    return CachedValueProvider.Result.create(mapOf(Angular2Framework.ID to depth), config.file,
                                             VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS)
  }
}