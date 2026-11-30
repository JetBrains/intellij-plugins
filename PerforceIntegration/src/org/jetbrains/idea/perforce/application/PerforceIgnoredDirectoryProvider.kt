// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.idea.perforce.application

import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.FilePath
import org.jetbrains.annotations.ApiStatus

@ApiStatus.Internal
interface PerforceIgnoredDirectoryProvider {
  fun isApplicable(project: Project): Boolean

  /** Returns true if the existing ignore rule applies to the directory and all its descendants. */
  fun isIgnoredDirectory(project: Project, directory: FilePath): Boolean

  companion object {
    val EP_NAME = ExtensionPointName.create<PerforceIgnoredDirectoryProvider>("Perforce.ignoredDirectoryProvider")
  }
}
