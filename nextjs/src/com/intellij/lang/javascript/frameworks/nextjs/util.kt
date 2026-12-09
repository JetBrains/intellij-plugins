package com.intellij.lang.javascript.frameworks.nextjs

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContext
import com.intellij.psi.PsiElement

internal fun isNextJsContext(element: PsiElement): Boolean =
  PolyContext.get("nextjs-project", element).let { it == "nextjs" || it == "true" }

internal fun isNextJsContext(file: VirtualFile, project: Project): Boolean =
  PolyContext.get("nextjs-project", file, project).let { it == "nextjs" || it == "true" }
