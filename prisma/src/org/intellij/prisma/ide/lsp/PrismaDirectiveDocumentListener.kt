// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.lsp

import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.event.BulkAwareDocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.ProjectLocator
import com.intellij.openapi.util.Key
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.isPrismaContractTextStart

private val WAS_CONTRACT: Key<Boolean> = Key.create("prisma.was.contract")

/**
 * Restarts the Prisma language servers of a project when an edit adds or removes the contract directive of a file.
 * The directive selects the server of the file, and a client asks which files it supports only when the file opens.
 *
 * Each change of a document calls the listener, so its work has a fixed limit:
 * a file type check, and two reads of the start of the document with [isPrismaContractTextStart].
 * A bulk update gets one check for all its changes.
 */
class PrismaDirectiveDocumentListener : BulkAwareDocumentListener.Simple {
  override fun beforeDocumentChange(document: Document) {
    val file = FileDocumentManager.getInstance().getFile(document)
    if (file == null || file.fileType != PrismaFileType) return
    document.putUserData(WAS_CONTRACT, isPrismaContractTextStart(document.immutableCharSequence))
  }

  override fun afterDocumentChange(document: Document) {
    val wasContract = document.getUserData(WAS_CONTRACT) ?: return
    document.putUserData(WAS_CONTRACT, null)
    if (wasContract == isPrismaContractTextStart(document.immutableCharSequence)) return

    val file = FileDocumentManager.getInstance().getFile(document) ?: return
    for (project in ProjectLocator.getInstance().getProjectsForFile(file)) {
      if (project != null && !project.isDisposed) restartPrismaServerAsync(project)
    }
  }
}
