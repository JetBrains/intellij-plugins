package com.intellij.lang.javascript.frameworks.nextjs

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContext
import com.intellij.psi.PsiElement

internal fun isNextJsContext(element: PsiElement): Boolean =
  isNextJsProject(PolyContext.get(NEXTJS_PROJECT_CONTEXT_KIND, element))

internal fun isNextJsContext(file: VirtualFile, project: Project): Boolean =
  isNextJsProject(PolyContext.get(NEXTJS_PROJECT_CONTEXT_KIND, file, project))

internal fun isNextJsContext(context: PolyContext): Boolean =
  isNextJsProject(context[NEXTJS_PROJECT_CONTEXT_KIND])

private fun isNextJsProject(name: String?): Boolean =
  name == "nextjs" || name == "true"

internal const val NEXTJS_PROJECT_CONTEXT_KIND: String = "nextjs-project"
