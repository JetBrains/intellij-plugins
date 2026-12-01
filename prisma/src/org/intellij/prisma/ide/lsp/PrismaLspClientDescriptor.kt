// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.ide.lsp

import com.intellij.application.options.CodeStyle
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.typescript.lsp.JSNodeLspClientDescriptor
import com.intellij.markdown.utils.convertMarkdownToHtml
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.impl.LoadTextUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.NlsSafe
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.Lsp4jClient
import com.intellij.platform.lsp.api.LspServerNotificationsHandler
import com.intellij.platform.lsp.api.customization.LspCodeLensCustomizer
import com.intellij.platform.lsp.api.customization.LspCodeLensDisabled
import com.intellij.platform.lsp.api.customization.LspCompletionDisabled
import com.intellij.platform.lsp.api.customization.LspCustomization
import com.intellij.platform.lsp.api.customization.LspDiagnosticsCustomizer
import com.intellij.platform.lsp.api.customization.LspDiagnosticsSupport
import com.intellij.platform.lsp.api.customization.LspDocumentHighlightsCustomizer
import com.intellij.platform.lsp.api.customization.LspDocumentHighlightsDisabled
import com.intellij.platform.lsp.api.customization.LspDocumentSymbolCustomizer
import com.intellij.platform.lsp.api.customization.LspDocumentSymbolDisabled
import com.intellij.platform.lsp.api.customization.LspFindReferencesDisabled
import com.intellij.platform.lsp.api.customization.LspFoldingRangeDisabled
import com.intellij.platform.lsp.api.customization.LspFormattingSupport
import com.intellij.platform.lsp.api.customization.LspGoToDefinitionDisabled
import com.intellij.platform.lsp.api.customization.LspGoToTypeDefinitionDisabled
import com.intellij.platform.lsp.api.customization.LspHoverDisabled
import com.intellij.platform.lsp.api.customization.LspInlayHintCustomizer
import com.intellij.platform.lsp.api.customization.LspInlayHintDisabled
import com.intellij.platform.lsp.api.customization.LspOptimizeImportsDisabled
import com.intellij.platform.lsp.api.customization.LspSelectionRangeCustomizer
import com.intellij.platform.lsp.api.customization.LspSelectionRangeDisabled
import com.intellij.platform.lsp.api.customization.LspSemanticTokensDisabled
import com.intellij.platform.lsp.api.customization.LspSignatureHelpCustomizer
import com.intellij.platform.lsp.api.customization.LspSignatureHelpDisabled
import com.intellij.platform.lsp.util.messageIfStringOrEmpty
import org.eclipse.lsp4j.ConfigurationItem
import org.eclipse.lsp4j.Diagnostic
import org.intellij.prisma.PrismaBundle
import org.intellij.prisma.ide.formatter.settings.PrismaCodeStyleSettings
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.prismaDialect
import org.intellij.prisma.lang.prismaDialectOf

class PrismaLspClientDescriptor(project: Project)
  : JSNodeLspClientDescriptor(project, PrismaLspServerActivationRule, PrismaBundle.message("prisma.framework.name")) {

  // code highlighting, references resolution, code completion, and hover info are implemented without using the LSP server
  override val lspCustomization: LspCustomization = object : LspCustomization() {
    override val semanticTokensCustomizer = LspSemanticTokensDisabled
    override val goToDefinitionCustomizer = LspGoToDefinitionDisabled
    override val goToTypeDefinitionCustomizer = LspGoToTypeDefinitionDisabled
    override val optimizeImportsCustomizer = LspOptimizeImportsDisabled
    override val completionCustomizer = LspCompletionDisabled
    override val hoverCustomizer = LspHoverDisabled
    override val findReferencesCustomizer = LspFindReferencesDisabled
    override val foldingRangeCustomizer = LspFoldingRangeDisabled
    override val inlayHintCustomizer: LspInlayHintCustomizer = LspInlayHintDisabled
    override val documentHighlightsCustomizer: LspDocumentHighlightsCustomizer = LspDocumentHighlightsDisabled
    override val documentSymbolCustomizer: LspDocumentSymbolCustomizer = LspDocumentSymbolDisabled
    override val signatureHelpCustomizer: LspSignatureHelpCustomizer = LspSignatureHelpDisabled
    override val selectionRangeCustomizer: LspSelectionRangeCustomizer = LspSelectionRangeDisabled
    override val codeLensCustomizer: LspCodeLensCustomizer = LspCodeLensDisabled

    override val diagnosticsCustomizer: LspDiagnosticsCustomizer = object : LspDiagnosticsSupport() {
      // The server skips an open contract, but it lints a Prisma 7 file together with all `.prisma` files of its directory on disk,
      // contracts included, and publishes Prisma 7 errors for them. This descriptor serves only the Prisma 7 server.
      override fun createAnnotation(holder: AnnotationHolder, diagnostic: Diagnostic, textRange: TextRange, quickFixes: List<IntentionAction>) {
        if (!holder.currentAnnotationSession.file.prismaDialect.isServedByPrisma7Server) return
        super.createAnnotation(holder, diagnostic, textRange, quickFixes)
      }

      override fun getTooltip(diagnostic: Diagnostic): @NlsSafe String = convertMarkdownToHtml(diagnostic.messageIfStringOrEmpty)
    }

    override val formattingCustomizer = object : LspFormattingSupport() {
      override fun shouldFormatThisFileExclusivelyByServer(file: VirtualFile, ideCanFormatThisFileItself: Boolean, serverExplicitlyWantsToFormatThisFile: Boolean): Boolean {
        if (file.fileType != PrismaFileType) return false
        // The Prisma 7 server returns no edits for a contract, and the native formatter follows the Prisma 8 formatter.
        // The platform can call the hook without the read lock, so the hook reads the document text, not the PSI.
        val text = FileDocumentManager.getInstance().getCachedDocument(file)?.immutableCharSequence ?: LoadTextUtil.loadText(file)
        if (!prismaDialectOf(text).isServedByPrisma7Server) return false
        return CodeStyle.getSettings(project).getCustomSettings(PrismaCodeStyleSettings::class.java).RUN_PRISMA_FMT_ON_REFORMAT
      }
    }
  }

  /**
   * Uses the platform client without the TypeScript diagnostics proxy.
   * The proxy keeps the pushed diagnostics for a TypeScript language service, and the Prisma integration has no such service.
   */
  override fun createLsp4jClient(handler: LspServerNotificationsHandler): Lsp4jClient = Lsp4jClient(handler)

  override fun getWorkspaceConfiguration(item: ConfigurationItem): Any? {
    if (item.section == "prisma") {
      return object {
        @Suppress("unused")
        val enableDiagnostics: Boolean = true
      }
    }
    return super.getWorkspaceConfiguration(item)
  }
}
