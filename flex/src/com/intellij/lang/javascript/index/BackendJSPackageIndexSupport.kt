package com.intellij.lang.javascript.index

import com.intellij.openapi.project.Project
import com.intellij.psi.search.GlobalSearchScope

class BackendJSPackageIndexSupport : JSPackageIndexSupport {
  override fun processElementsInScope(
    packageName: String,
    targetName: String?,
    processor: PackageElementsProcessor?,
    searchScope: GlobalSearchScope?,
    project: Project?,
  ): Boolean =
    JSPackageIndex.processElementsInScope(packageName, targetName, processor, searchScope, project)
}