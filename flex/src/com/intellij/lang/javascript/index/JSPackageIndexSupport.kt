package com.intellij.lang.javascript.index

import com.intellij.idea.AppModeAssertions.assertBackend
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.psi.search.GlobalSearchScope

interface JSPackageIndexSupport {
  fun processElementsInScope(
    packageName: String,
    targetName: String?,
    processor: PackageElementsProcessor?,
    searchScope: GlobalSearchScope?,
    project: Project?,
  ): Boolean

  companion object {
    @JvmStatic
    val instance: JSPackageIndexSupport get() {
      assertBackend(true)
      return service()
    }
  }
}