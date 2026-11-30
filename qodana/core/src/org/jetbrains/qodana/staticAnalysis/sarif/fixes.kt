package org.jetbrains.qodana.staticAnalysis.sarif

import com.intellij.codeInspection.DefaultInspectionToolResultExporter
import com.intellij.codeInspection.GlobalSimpleInspectionTool
import com.intellij.codeInspection.InspectionEngine
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemDescriptorUtil
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.codeInspection.actions.CleanupInspectionUtil
import com.intellij.codeInspection.ex.GlobalInspectionContextEx
import com.intellij.codeInspection.ex.InspectionManagerEx
import com.intellij.codeInspection.ex.InspectionToolWrapper
import com.intellij.codeInspection.ex.LocalInspectionToolWrapper
import com.intellij.concurrency.ConcurrencyUtils
import com.intellij.diagnostic.rethrowControlFlowException
import com.intellij.formatting.service.AsyncDocumentFormattingService
import com.intellij.ide.actionsOnSave.impl.ActionsOnSaveFileDocumentManagerListener
import com.intellij.ide.actionsOnSave.impl.ActionsOnSaveManager
import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommand
import com.intellij.modcommand.ModCommandExecutor
import com.intellij.modcommand.ModCommandQuickFix
import com.intellij.modcommand.ModCommandService
import com.intellij.modcommand.ModCompositeCommand
import com.intellij.modcommand.ModUpdateFileText
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.WriteIntentReadAction
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.readActionBlocking
import com.intellij.openapi.application.writeIntentReadAction
import com.intellij.openapi.command.executeCommand
import com.intellij.openapi.command.writeCommandAction
import com.intellij.openapi.diagnostic.ControlFlowException
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.editor.Document
import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.blockingContextScope
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.toNioPathOrNull
import com.intellij.platform.util.coroutines.mapConcurrent
import com.intellij.psi.PsiBinaryFile
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.util.PairProcessor
import com.jetbrains.qodana.sarif.model.Result
import com.jetbrains.qodana.sarif.model.Run
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.annotations.VisibleForTesting
import org.jetbrains.qodana.QodanaBundle
import org.jetbrains.qodana.license.isFixesAvailable
import org.jetbrains.qodana.staticAnalysis.StaticAnalysisDispatchers
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaConfig
import org.jetbrains.qodana.staticAnalysis.inspections.runner.QodanaRunContext
import org.jetbrains.qodana.staticAnalysis.inspections.runner.QodanaRunner
import org.jetbrains.qodana.staticAnalysis.inspections.runner.projectPath
import org.jetbrains.qodana.staticAnalysis.inspections.runner.runTaskAndLogTime
import java.nio.file.Path

private val LOG = logger<QodanaRunner>()

const val ALLOW_NON_BATCH_FIXES = "qodana.allow.non.batch.fixes"

/** `fixesStrategy` asks for fixes. One half of the gate [maybeApplyFixes] applies. */
@ApiStatus.Internal
fun QodanaConfig.wantsFixes(): Boolean = fixesStrategy != FixesStrategy.NONE

/** The licence permits fixes. The other half of that gate. */
@ApiStatus.Internal
fun QodanaConfig.canApplyFixes(): Boolean = license.type.isFixesAvailable()

/**
 * Whether this run applies fixes at all. Both halves of [maybeApplyFixes]' gate, in one place, so a caller
 * that has to predict the answer before the fixes stage runs cannot drift from what that stage decides.
 */
@ApiStatus.Internal
fun QodanaConfig.willApplyFixes(): Boolean = wantsFixes() && canApplyFixes()

suspend fun maybeApplyFixes(sarifRun: Run, runContext: QodanaRunContext) {
  val disableDefaultFixesStrategy = System.getProperty("qodana.disable.default.fixes.strategy", "false").toBoolean()
  if (!runContext.config.wantsFixes()) return
  if (!runContext.config.canApplyFixes()) {
    runContext.messageReporter.reportMessage(1, "Fixes are not available for license type: ${runContext.config.license.type}")
    return
  }

  val fixesLogger = FixesLogger()
  runTaskAndLogTime(runContext.config.fixesStrategy.stageName) {
    try {
      QuickFixesStrategyProvider.runCustomProviders(sarifRun, runContext)
      if (!disableDefaultFixesStrategy) {
        applyFixes(sarifRun, runContext, fixesLogger)
      }
    }
    finally {
      withContext(StaticAnalysisDispatchers.UI + NonCancellable) {
        saveDocumentsAndRunActionsOnSave(runContext.project)
      }
      fixesLogger.logFixesAsJson("fixes.json")
      if (fixesLogger.diffIncluded) {
        fixesLogger.logFileModificationsAsJson("files-modifications.json")
      }
    }
  }
}

@VisibleForTesting
internal val ACTION_ON_SAVE_EP: ExtensionPointName<ActionsOnSaveFileDocumentManagerListener.ActionOnSave> =
  ExtensionPointName("com.intellij.actionOnSave")

/**
 * Saves every modified document, runs the actions on save (gofmt and alike) on it, and saves it again.
 * The formatters run synchronously.
 * The first save is necessary because some actions on save read the file from the disk.
 * When an action on save fails on a document, the later actions do not run on it, and the second save skips it.
 *
 * Do not replace this function with [FileDocumentManager.saveAllDocuments]: then [ActionsOnSaveManager] runs the actions on save,
 * and a synchronous formatter cancels the later actions of the document.
 *
 * Other code can start the actions on save of [ActionsOnSaveManager] with [FileDocumentManager.saveAllDocuments],
 * for example a Go module reload. The function waits for these actions before the first save and after the second save.
 * The second wait comes after the flag below is restored, so that these actions run with their usual formatting.
 *
 * [AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY] is per-document state which outlives the save,
 * so the previous value of every touched document is restored afterwards.
 */
private suspend fun saveDocumentsAndRunActionsOnSave(project: Project) {
  val actionsOnSaveManager = ActionsOnSaveManager.getInstance(project)
  actionsOnSaveManager.awaitPendingActions()
  val documents = FileDocumentManager.getInstance().unsavedDocuments.toList()
  val previousSyncFormatting = documents.associateWith { it.getUserData(AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY) }
  try {
    for (document in documents) {
      document.putUserData(AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY, true)
    }
    saveDocuments(project, documents)
    val failedDocuments = runActionsOnSave(project, documents)
    saveDocuments(project, documents - failedDocuments)
  }
  finally {
    for ((document, previousValue) in previousSyncFormatting) {
      document.putUserData(AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY, previousValue)
    }
  }
  actionsOnSaveManager.awaitPendingActions()
}

private suspend fun saveDocuments(project: Project, documents: Collection<Document>) {
  writeIntentReadAction {
    PsiDocumentManager.getInstance(project).commitAllDocuments()
    val fileDocumentManager = FileDocumentManager.getInstance()
    for (document in documents) {
      fileDocumentManager.saveDocument(document)
    }
  }
}

/** @return the documents on which an action on save failed */
private suspend fun runActionsOnSave(project: Project, documents: List<Document>): Set<Document> {
  val (actionsOnSave, projectDocuments) = readAction {
    val fileIndex = ProjectFileIndex.getInstance(project)
    val actions = ACTION_ON_SAVE_EP.extensionList.filter { it.isEnabledForProject(project) }
    val projectDocuments = documents.filter { document ->
      FileDocumentManager.getInstance().getFile(document)?.let { fileIndex.isInContent(it) } == true
    }
    actions to projectDocuments
  }
  if (actionsOnSave.isEmpty() || projectDocuments.isEmpty()) return emptySet()

  writeIntentReadAction {
    for (actionOnSave in actionsOnSave) {
      tryRunActionOnSave(actionOnSave.javaClass.name) {
        actionOnSave.processDocuments(project, projectDocuments.toTypedArray())
      }
    }
  }
  val documentUpdatingActions = actionsOnSave.filterIsInstance<ActionsOnSaveFileDocumentManagerListener.DocumentUpdatingActionOnSave>()
  val failedDocuments = HashSet<Document>()
  withContext(Dispatchers.Default) {
    for (document in projectDocuments) {
      for (actionOnSave in documentUpdatingActions) {
        val succeeded = tryRunActionOnSave(actionOnSave.presentableName) {
          actionOnSave.updateDocument(project, document)
        }
        if (!succeeded) {
          failedDocuments.add(document)
          break
        }
      }
    }
  }
  return failedDocuments
}

/**
 * Runs one action on save and logs its failure, so that the failure does not stop the save of the other documents.
 * The caller is not cancellable, so a cancellation exception comes from the action itself and counts as a failure.
 * A [VirtualMachineError] is not a failure of the action, and the function rethrows it.
 *
 * @return `false` when the action fails
 */
private inline fun tryRunActionOnSave(name: String, action: () -> Unit): Boolean {
  try {
    action()
    return true
  }
  catch (e: Throwable) {
    if (e is VirtualMachineError) throw e
    if (e is ControlFlowException || e is CancellationException) {
      LOG.warn("Action on save '$name' was canceled: $e")
    }
    else {
      LOG.error("Action on save '$name' failed", e)
    }
    return false
  }
}

private suspend fun applyFixes(sarifRun: Run, runContext: QodanaRunContext, fixesLogger: FixesLogger) {
  val projectDir = VfsUtil.findFile(runContext.projectPath, false)
  val grouped = sarifRun.results.groupBy { result -> result.locations[0].physicalLocation.artifactLocation.uri }
  val cleanup = runContext.config.fixesStrategy == FixesStrategy.CLEANUP
  LOG.debug("Applying fixes. ${grouped.size} files to process.")
  supervisorScope {
    grouped.forEach { (uri, results) ->
      try {
        runFixesForFile(runContext, uri, results, projectDir, cleanup, fixesLogger)
      }
      catch (e: Exception) {
        rethrowControlFlowException(e)
        LOG.error("Failed to apply fixes for $uri", e)
      }
    }
    if (fixesLogger.diffIncluded) {
      launch {
        withContext(Dispatchers.Default) {
          fixesLogger.commitFilesModificationsLog()
        }
      }
    }
  }
}

private suspend fun runFixesForFile(
  runContext: QodanaRunContext,
  uri: String,
  results: List<Result>,
  projectDir: VirtualFile?,
  cleanup: Boolean,
  fixesLogger: FixesLogger
) {
  runContext.messageReporter.reportMessage(1, "Checking fixes for $uri")
  val problems = reconstructProblems(results, uri, projectDir, runContext, cleanup)

  if (problems.isEmpty()) {
    LOG.debug("Applying fixes. Problems for $uri not found.")
    return
  }

  val (cleanupProblems, otherProblems) = problems.partition { it.first.isCleanupTool }
  LOG.debug("Applying fixes. $uri has ${cleanupProblems.size} cleanup problems and ${otherProblems.size} other problems.")
  val appliedCleanupFixes = applyCleanup(runContext, cleanupProblems, uri, fixesLogger)
  val appliedOtherFixes = applyOther(runContext, otherProblems, uri, fixesLogger)
  val appliedFixes = appliedCleanupFixes + appliedOtherFixes
  runContext.messageReporter.reportMessage(1, "Number of fixes applied for $uri: $appliedFixes")
}

private suspend fun reconstructProblems(results: List<Result>,
                                        uri: String,
                                        projectDir: VirtualFile?,
                                        runContext: QodanaRunContext,
                                        cleanup: Boolean): List<Pair<InspectionToolWrapper<*, *>, List<ProblemDescriptor>>> {
  val inspections = results.map { it.ruleId }.toSet()
  val file = VfsUtil.findRelativeFile(uri, projectDir) ?: return emptyList()
  val psiFile = readAction { PsiManager.getInstance(runContext.project).findFile(file) } ?: return emptyList()
  if (psiFile is PsiBinaryFile || psiFile.fileType.isBinary) return emptyList()
  val psiFileTextLength = readAction { psiFile.textLength }

  val textRange = TextRange(0, psiFileTextLength)
  val toolWrappers = runContext.qodanaProfile.effectiveProfile.tools
  val toolWrappersEnabled = toolWrappers
    .filter { inspections.contains(it.shortName) }
    .mapNotNull { it.getEnabledTool(psiFile) }
    .filter { !cleanup || it.isCleanupTool }

  val localToolWrappers = toolWrappersEnabled.filterIsInstance<LocalInspectionToolWrapper>()

  val globalSimpleToolWrappers = toolWrappersEnabled.filter { it.tool is GlobalSimpleInspectionTool }

  val problems = mutableListOf<Pair<InspectionToolWrapper<*, *>, List<ProblemDescriptor>>>()

  val localProblems = readActionBlocking {
    ConcurrencyUtils.runWithIndicatorOrContextCancellation {
    InspectionEngine.inspectEx(
      localToolWrappers,
      psiFile,
      textRange,
      textRange,
      false,
      runContext.scope.isAnalyzeInjectedCode,
      true,
        PairProcessor.alwaysTrue()
    )
  }}.toList()
  problems.addAll(localProblems)

  val globalSimpleProblems = inspectGlobalSimpleTools(globalSimpleToolWrappers, runContext.project, psiFile)
  problems.addAll(globalSimpleProblems)

  return problems
}

private suspend fun inspectGlobalSimpleTools(globalToolWrappers: List<InspectionToolWrapper<*, *>>,
                                             project: Project,
                                             psiFile: PsiFile): List<Pair<InspectionToolWrapper<*, *>, List<ProblemDescriptor>>> {
  if (globalToolWrappers.isEmpty()) return emptyList()

  val managerEx = InspectionManagerEx.getInstance(project)
  val globalContext = managerEx.createNewGlobalContext() as GlobalInspectionContextEx

  return globalToolWrappers.mapConcurrent { wrapper ->
    val globalSimpleTool = wrapper.tool as GlobalSimpleInspectionTool
    val problemsHolder = ProblemsHolder(managerEx, psiFile, false)
    val problemDescriptionsProcessor = DefaultInspectionToolResultExporter(wrapper, globalContext)
    readActionBlocking {
      globalSimpleTool.checkFile(psiFile, managerEx, problemsHolder, globalContext, problemDescriptionsProcessor)
    }
    Pair(wrapper, problemsHolder.results)
  }.toList()
}

private suspend fun applyCleanup(
  runContext: QodanaRunContext,
  problems: List<Pair<InspectionToolWrapper<*, *>, List<ProblemDescriptor>>>,
  uri: String,
  fixesLogger: FixesLogger
): Int {
  if (problems.isEmpty()) return 0
  return withContext(Dispatchers.EDT) {
    blockingContextScope {
      //readaction is not enough
      WriteIntentReadAction.compute {
        var counter = 0
        val toolByProblem = LinkedHashMap<ProblemDescriptor, InspectionToolWrapper<*, *>>()
        val sortedProblems = CleanupInspectionUtil.getInstance().sortDescriptions(
          problems.flatMap { (tool, problemDescriptors) ->
            problemDescriptors.onEach { problem ->
              toolByProblem[problem] = tool
            }
          }
        )

        LOG.debug("Applying cleanup ${sortedProblems.size} fixes for $uri")
        sortedProblems.forEach { problem ->
          val tool = toolByProblem.getValue(problem)
          val textBefore: CharSequence? = if (fixesLogger.diffIncluded)
            problem.containingFileText(true) else null

          val fixesTask = CleanupInspectionUtil.getInstance().applyFixesNoSort(
            runContext.project, QodanaBundle.message("apply.fixes.command"), listOf(problem), null, true)

          if (fixesTask.numberOfSucceededFixes > 0) {
            val problemMessage = problem.messageWithLine()
            fixesLogger.logAppliedFix(runContext.messageReporter, tool, problemMessage, uri, problem, uri)

            if (fixesLogger.diffIncluded && textBefore != null) {
              fixesLogger.addFileModificationToQueue(uri, problemMessage, textBefore, problem.containingFileText())
            }
          }
          counter += fixesTask.numberOfSucceededFixes
        }

        LOG.debug("Cleanup fixes for $uri applied")
        counter
      }
    }
  }
}

private suspend fun applyOther(
  runContext: QodanaRunContext,
  problems: List<Pair<InspectionToolWrapper<*, *>, List<ProblemDescriptor>>>,
  uri: String,
  fixesLogger: FixesLogger
): Int {
  if (problems.isEmpty()) return 0

  LOG.debug("Applying fixes for $uri")
  val fixed = fixProblems(runContext, problems, uri, fixesLogger)
  LOG.debug("Applying fixes for $uri is finished. $fixed problems were fixed.")
  return fixed
}


private suspend fun fixProblems(
  runContext: QodanaRunContext,
  problems: List<Pair<InspectionToolWrapper<*, *>, List<ProblemDescriptor>>>,
  uri: String,
  fixesLogger: FixesLogger
): Int {
  var counter = 0
  problems.forEach { (tool, problemDescriptors) ->
    problemDescriptors.forEach { problem ->
      val (descriptionMessage, isElementValid) = readAction { problem.messageWithLine() to problem.isElementValid() }
      if (!isElementValid) {
        LOG.debug("Element for problem '$descriptionMessage' is invalid. Fix won't be applied.")
        return@forEach
      }
      try {
        if (tryToFixProblem(runContext, problem, descriptionMessage, tool, uri, fixesLogger)) {
          counter++
        }
      }
      catch (e: Exception) {
        rethrowControlFlowException(e)
        LOG.error("Fixes apply error for problem '$descriptionMessage'", e)
      }
    }
  }
  return counter
}

private suspend fun tryToFixProblem(
  runContext: QodanaRunContext,
  descriptor: ProblemDescriptor,
  descriptionMessage: String,
  toolWrapper: InspectionToolWrapper<*, *>,
  uri: String,
  fixesLogger: FixesLogger
): Boolean {
  if (tryToApplyModCommandFixes(runContext, descriptor, descriptionMessage, toolWrapper, uri, fixesLogger)) return true

  if (!java.lang.Boolean.getBoolean(ALLOW_NON_BATCH_FIXES)) return false
  return writeCommandAction(runContext.project, QodanaBundle.message("apply.fixes.command")) {
    tryToApplyNonModCommandFix(runContext, descriptor, descriptionMessage, toolWrapper, uri, fixesLogger)
  }
}

private fun tryToApplyNonModCommandFix(
  runContext: QodanaRunContext,
  descriptor: ProblemDescriptor,
  descriptionMessage: String,
  toolWrapper: InspectionToolWrapper<*, *>,
  uri: String,
  fixesLogger: FixesLogger
): Boolean {
  val project = runContext.project
  val nonModCommandFix = descriptor.fixes?.firstOrNull { it !is ModCommandQuickFix }
  if (nonModCommandFix == null) {
    LOG.debug("No batch fix for problem '$descriptionMessage' is found.")
    return false
  }
  if (!descriptor.isElementValid()) {
    LOG.debug("Element for problem '$descriptionMessage' is invalid. Fix won't be applied.")
    return false
  }
  LOG.debug("Non-batch fix for problem '$descriptionMessage' is found.")
  val textBefore = if (fixesLogger.diffIncluded) descriptor.containingFileText(true) else null
  nonModCommandFix.applyFix(project, descriptor)
  LOG.debug("Non-batch fix for problem '$descriptionMessage' is applied successfully.")
  PsiDocumentManager.getInstance(project).apply {
    if (uncommittedDocuments.isEmpty()) {
      fixesLogger.logAppliedFix(runContext.messageReporter, toolWrapper, descriptionMessage, uri, nonModCommandFix.name,
                                FixesLogger.FILE_NOT_CAPTURED_MESSAGE)
    }
    uncommittedDocuments.forEach { uncommitedDoc ->
      val psiFile = getPsiFile(uncommitedDoc)
      psiFile?.virtualFile?.let { file ->
        fixesLogger.logAppliedFix(runContext.messageReporter, toolWrapper, descriptionMessage, uri,
                                  nonModCommandFix.name, file.relativePath(runContext.config.projectPath))
      }
      if (textBefore != null && psiFile != null) {
        fixesLogger.addFileModificationToQueue(psiFile.virtualFile.relativePath(runContext.config.projectPath),
                                               descriptionMessage, textBefore, uncommitedDoc.charsSequence)
      }
    }
  }
  PsiDocumentManager.getInstance(project).commitAllDocuments()
  return true
}

private suspend fun tryToApplyModCommandFixes(
  runContext: QodanaRunContext,
  descriptor: ProblemDescriptor,
  descriptionMessage: String,
  toolWrapper: InspectionToolWrapper<*, *>,
  uri: String,
  fixesLogger: FixesLogger
): Boolean {
  val project = runContext.project
  val fixes = descriptor.fixes?.filterIsInstance<ModCommandQuickFix>() ?: emptyList()
  LOG.debug("${fixes.size} fixes for problem '$descriptionMessage' are found.")
  for (fix in fixes) {
    val prepared = withContext(Dispatchers.Default) { readAction { prepareModCommandFix(project, descriptor, fix) } }
    if (prepared == null) {
      LOG.debug("Fix '${fix.familyName}' for problem '$descriptionMessage' is not available.")
      continue
    }
    val result = withContext(Dispatchers.EDT) {
      writeIntentReadAction {
        var result: ModCommandExecutor.BatchExecutionResult = ModCommandExecutor.Result.ABORT
        executeCommand(project, QodanaBundle.message("apply.fixes.command")) {
          result = ModCommandExecutor.getInstance().executeInBatch(prepared.context, prepared.command)
        }
        PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(prepared.context.file.fileDocument)
        result
      }
    }
    if (result == ModCommandExecutor.Result.SUCCESS) {
      LOG.debug("Fix for problem '$descriptionMessage' is applied successfully.")
      logModCommand(runContext, toolWrapper, descriptionMessage, uri, prepared.name, prepared.command, fixesLogger)
      return true
    } else {
      LOG.debug("Fix attempt for problem '$descriptionMessage' failed with message '${result.message}'.")
    }
  }
  return false
}

private class PreparedModCommandFix(val context: ActionContext, val command: ModCommand, val name: String)

private fun prepareModCommandFix(project: Project, descriptor: ProblemDescriptor, fix: ModCommandQuickFix): PreparedModCommandFix? {
  if (!descriptor.isElementValid()) return null
  val context = ActionContext.from(descriptor)
  val action = ModCommandService.getInstance().unwrap(fix)
  if (action != null && action.getPresentation(context) == null) return null
  return PreparedModCommandFix(context, fix.perform(project, descriptor), fix.name)
}

private fun logModCommand(
  runContext: QodanaRunContext,
  toolWrapper: InspectionToolWrapper<*, *>,
  problemMessage: String,
  problemOriginFilePath: String,
  fixText: String,
  modCommand: ModCommand,
  fixesLogger: FixesLogger
) {
  when (modCommand) {
    is ModUpdateFileText -> {
      modCommand.modifiedFiles().forEach {
        fixesLogger.logAppliedFix(runContext.messageReporter, toolWrapper, problemMessage, problemOriginFilePath, fixText,
                                  it.relativePath(runContext.config.projectPath))
      }
      if (fixesLogger.diffIncluded) {
        fixesLogger.addFileModificationToQueue(modCommand.file.relativePath(runContext.config.projectPath), problemMessage,
                                               modCommand.oldText, modCommand.newText)
      }
    }
    is ModCompositeCommand -> {
      modCommand.commands.forEach {
        logModCommand(runContext, toolWrapper, problemMessage, problemOriginFilePath, fixText, it, fixesLogger)
      }
    }
    else -> {
      fixesLogger.logAppliedFix(runContext.messageReporter, toolWrapper, problemMessage, problemOriginFilePath, fixText,
                                FixesLogger.TEXT_NOT_CAPTURED_MESSAGE)
    }
  }
}

private fun VirtualFile.relativePath(base: Path) = toNioPathOrNull()?.let { FileUtil.toSystemIndependentName(base.relativize(it).toString()) } ?: path

private fun ProblemDescriptor.isElementValid(): Boolean = psiElement?.isValid == true

private fun ProblemDescriptor.messageWithLine() =
  "${lineNumber}: ${ProblemDescriptorUtil.renderDescriptionMessage(this, psiElement)}"

private fun ProblemDescriptor.containingFileText(copy: Boolean = false) =
  psiElement?.containingFile?.fileDocument?.let { if (copy) it.text else it.charsSequence } ?: FixesLogger.TEXT_NOT_CAPTURED_MESSAGE
