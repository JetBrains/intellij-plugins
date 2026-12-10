package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.analysis.AnalysisScope
import com.intellij.application.options.CodeStyle
import com.intellij.codeInsight.actions.onSave.FormatOnSaveOptions
import com.intellij.codeInsight.actions.onSave.OptimizeImportsOnSaveOptions
import com.intellij.codeInspection.GlobalInspectionContext
import com.intellij.codeInspection.GlobalInspectionTool
import com.intellij.codeInspection.GlobalSimpleInspectionTool
import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptionsProcessor
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.codeInspection.QuickFix
import com.intellij.formatting.FormattingContext
import com.intellij.formatting.FormattingMode
import com.intellij.formatting.service.AsyncDocumentFormattingService
import com.intellij.formatting.service.AsyncFormattingRequest
import com.intellij.formatting.service.FormattingService
import com.intellij.ide.actionsOnSave.impl.ActionsOnSaveFileDocumentManagerListener
import com.intellij.ide.actionsOnSave.impl.ActionsOnSaveManager
import com.intellij.ide.highlighter.JavaFileType
import com.intellij.lang.annotation.ProblemGroup
import com.intellij.lang.java.JavaLanguage
import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommand
import com.intellij.modcommand.ModCommandAction
import com.intellij.modcommand.ModCommandQuickFix
import com.intellij.modcommand.ModPsiUpdater
import com.intellij.modcommand.ModUpdateFileText
import com.intellij.modcommand.Presentation
import com.intellij.modcommand.PsiUpdateModCommandQuickFix
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.openapi.application.writeIntentReadAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.command.writeCommandAction
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.psi.PsiBinaryFile
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiMethod
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.ExtensionTestUtil
import com.intellij.testFramework.LoggedErrorProcessor
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.concurrency.ThreadingAssertions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.inspections.incorrectFormatting.IncorrectFormattingResultHandlerProviderQodana.Companion.QODANA_ENABLE_NEW_INCORRECT_FORMATTING_OUTPUT_PROPERTY
import org.jetbrains.qodana.staticAnalysis.sarif.ALLOW_NON_BATCH_FIXES
import org.jetbrains.qodana.staticAnalysis.sarif.MAX_ACTIONS_ON_SAVE_WAIT_ROUNDS
import org.jetbrains.qodana.staticAnalysis.testFramework.logRecordsFrom
import org.jetbrains.qodana.staticAnalysis.testFramework.reinstantiateInspectionRelatedServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.absolutePathString
import kotlin.io.path.readText
import kotlin.time.Duration.Companion.seconds

@TestDataPath("\$CONTENT_ROOT/testData/QodanaQuickFixesApplyTest")
@TestApplication
class QodanaQuickFixesApplyTest: QodanaQuickFixesCommonTests(FixesStrategy.APPLY) {

  @Test
  fun testUnnecessaryCompare() {
    quickFixes.runTest("qodana.recommended")
  }

  @Test
  fun testIncorrectFormattingSimple() {
    withNewIncorrectFormattingOutput {
      quickFixes.runTestWithProfilePath(qodana.getTestDataPath("profile.yaml").absolutePathString())
      assertIncorrectFormattingRegionInvariant()
    }
  }

  @Test
  fun testIncorrectFormatting() {
    withNewIncorrectFormattingOutput {
      quickFixes.runTestWithProfilePath(qodana.getTestDataPath("profile.yaml").absolutePathString())
      assertIncorrectFormattingRegionInvariant()
    }
  }

  @Test
  fun testIncorrectFormattingWithAnotherInspections() {
    withNewIncorrectFormattingOutput {
      quickFixes.runTestWithProfilePath(qodana.getTestDataPath("profile.yaml").absolutePathString())
      assertIncorrectFormattingRegionInvariant()
    }
  }

  @Test
  fun testUnusedImports() {
    quickFixes.runTest("qodana.single:UNUSED_IMPORT")
  }

  @Test
  fun testSeveralGlobalSimpleInspections() {
    val tool = TestGlobalSimpleInspectionTool()
    qodana.registerGlobalTool(tool)
    reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
    quickFixes.runTestWithProfilePath(qodana.getTestDataPath("profile.yaml").absolutePathString())
  }

  @Test
  fun testModCommandChooseActionExecutedWithoutWriteLock() {
    runTestWithGlobalSimpleTool(ChooseActionGlobalSimpleInspectionTool())
  }

  @Test
  fun testNextModCommandFixAppliedWhenPreviousFails() {
    runTestWithGlobalSimpleTool(OutdatedFixFirstGlobalSimpleInspectionTool())
  }

  @Test
  fun testUnavailableModCommandFixSkipped() {
    runTestWithGlobalSimpleTool(UnavailableFixFirstGlobalSimpleInspectionTool())
  }

  @Test
  fun testNonModCommandFixAppliedInWriteCommand() {
    val previousValue = System.getProperty(ALLOW_NON_BATCH_FIXES)
    System.setProperty(ALLOW_NON_BATCH_FIXES, "true")
    try {
      runTestWithGlobalSimpleTool(NonModCommandGlobalSimpleInspectionTool())
    }
    finally {
      if (previousValue == null) System.clearProperty(ALLOW_NON_BATCH_FIXES) else System.setProperty(ALLOW_NON_BATCH_FIXES, previousValue)
    }
  }

  @Test
  fun testBinaryFileProblem() {
    qodana.registerGlobalTool(BinaryFileGlobalInspectionTool())
    reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
    qodana.updateQodanaConfig {
      it.copy(profile = QodanaProfileConfig.fromPath(qodana.getTestDataPath("profile.yaml").absolutePathString()))
    }
    val records = logRecordsFrom(QodanaRunner::class.java.name) {
      qodana.runAnalysis()
    }
    val uris = qodana.manager.sarifRun.results.map { it.locations[0].physicalLocation.artifactLocation.uri }
    assertEquals(listOf("test-module/icon.png"), uris)
    assertEquals(emptyList<Any>(), records)
  }

  private fun runTestWithGlobalSimpleTool(tool: TestGlobalSimpleInspectionTool) {
    qodana.registerGlobalTool(tool)
    reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
    quickFixes.runTestWithProfilePath(qodana.getTestDataPath("profile.yaml").absolutePathString())
  }

  private fun assertIncorrectFormattingRegionInvariant() {
    val results = qodana.manager.sarifRun.results
    results.filter { it.properties?.get("problemType") == ProblemType.INCORRECT_FORMATTING.toString() }.forEach { result ->
      for (location in result.locations) {
        assertEquals(location.physicalLocation?.region?.startLine, 0)
        assertEquals(location.physicalLocation?.region?.startColumn, 0)
        assertEquals(location.physicalLocation?.region?.charLength, 0)
      }
    }
  }

  /**
   * A fix deletes the only user of an import, and a slow async formatter runs on save.
   * The formatter's result must reach the disk, and "Optimize imports" must still remove the import.
   */
  @Test
  fun testSlowAsyncFormatterOutputReachesDisk() {
    val formatter = SlowAppendingFormatter()
    ExtensionTestUtil.maskExtensions(FormattingService.EP_NAME, listOf(formatter) + FormattingService.EP_NAME.extensionList, qodana.testRootDisposable)
    withFormatAndOptimizeImportsOnSave {
      runTestWithGlobalSimpleTool(DeleteMethodGlobalSimpleInspectionTool())
    }
    assertEquals(1, formatter.calls.get())
  }

  /**
   * A fix that formats the document itself races with "Optimize imports" on save.
   * The formatter cannot run synchronously, so the fix returns before the formatter writes its result back.
   */
  @Test
  fun testFixFormattingIsNotLostToOptimizeImportsOnSave() {
    val formatter = SlowAppendingFormatter(supportsSynchronousFormatting = false)
    ExtensionTestUtil.maskExtensions(FormattingService.EP_NAME, listOf(formatter) + FormattingService.EP_NAME.extensionList, qodana.testRootDisposable)
    val optimizeImportsOnSaveOptions = OptimizeImportsOnSaveOptions.getInstance(qodana.project)
    val wasOptimizeImportsOnSaveEnabled = optimizeImportsOnSaveOptions.isRunOnSaveEnabled
    optimizeImportsOnSaveOptions.isRunOnSaveEnabled = true
    val previousAllowNonBatchFixes = System.setProperty(ALLOW_NON_BATCH_FIXES, "true")
    try {
      runTestWithGlobalSimpleTool(DeleteMethodAndFormatGlobalSimpleInspectionTool())
    }
    finally {
      optimizeImportsOnSaveOptions.isRunOnSaveEnabled = wasOptimizeImportsOnSaveEnabled
      if (previousAllowNonBatchFixes == null) System.clearProperty(ALLOW_NON_BATCH_FIXES)
      else System.setProperty(ALLOW_NON_BATCH_FIXES, previousAllowNonBatchFixes)
    }
    assertEquals(1, formatter.calls.get())
  }

  /**
   * Shows the platform bug IJPL-263501: with [AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY],
   * [FileDocumentManager.saveAllDocuments] skips "Optimize imports" after the formatter.
   * Qodana does not set the flag for this reason. When this test fails, IJPL-263501 is fixed.
   */
  @Test
  fun testPlatformSaveKeepsUnusedImportAfterSynchronousFormatter() {
    val formatter = installSameTextFormatter()
    val savedText = withFormatAndOptimizeImportsOnSave {
      deleteMethodAndSaveAllDocumentsSynchronously()
    }
    assertEquals(1, formatter.calls.get())
    assertTrue(savedText.contains(UNUSED_IMPORT))
  }

  @Test
  fun testSaveWaitsForActionsOnSaveStartedByOtherCode() {
    val actionOnSave = SaveAllDocumentsActionOnSave()
    ExtensionTestUtil.maskExtensions(ACTION_ON_SAVE_EP, listOf(actionOnSave) + ACTION_ON_SAVE_EP.extensionList, qodana.testRootDisposable)
    quickFixes.runTest("qodana.recommended")
    assertEquals(2, actionOnSave.calls.get())
    assertTrue(actionOnSave.managerActionFinished)
  }

  /** An action on save that keeps restarting the actions on save must not block the save of the fixes. */
  @Test
  fun testRestartingActionOnSaveDoesNotBlockSave() {
    val actionOnSave = RestartingActionOnSave(qodana.qodanaConfig.projectPath.resolve("test-module/Other.java"))
    ExtensionTestUtil.maskExtensions(ACTION_ON_SAVE_EP, listOf(actionOnSave) + ACTION_ON_SAVE_EP.extensionList, qodana.testRootDisposable)
    val warnings = Collections.synchronizedList(ArrayList<String>())
    try {
      LoggedErrorProcessor.executeWith<Throwable>(object : LoggedErrorProcessor() {
        override fun processWarn(category: String, message: String, t: Throwable?): Boolean {
          warnings.add(message)
          return super.processWarn(category, message, t)
        }
      }) {
        quickFixes.runTest("qodana.recommended")
      }
    }
    finally {
      actionOnSave.stopped.set(true)
      waitForAllActionsOnSave()
    }
    assertTrue(warnings.any { it.contains("$MAX_ACTIONS_ON_SAVE_WAIT_ROUNDS iterations") })
    assertTrue(actionOnSave.calls.get() > MAX_ACTIONS_ON_SAVE_WAIT_ROUNDS)
  }

  @Suppress("RAW_RUN_BLOCKING")
  private fun waitForAllActionsOnSave() {
    val actionsOnSaveManager = ActionsOnSaveManager.getInstance(qodana.project)
    runBlocking {
      while (actionsOnSaveManager.hasPendingActions()) {
        actionsOnSaveManager.awaitPendingActions()
      }
    }
  }

  private fun installSameTextFormatter(): SameTextFormatter {
    val formatter = SameTextFormatter()
    ExtensionTestUtil.maskExtensions(FormattingService.EP_NAME, listOf(formatter) + FormattingService.EP_NAME.extensionList, qodana.testRootDisposable)
    return formatter
  }

  private fun <T> withFormatAndOptimizeImportsOnSave(action: () -> T): T {
    val formatOnSaveOptions = FormatOnSaveOptions.getInstance(qodana.project)
    val optimizeImportsOnSaveOptions = OptimizeImportsOnSaveOptions.getInstance(qodana.project)
    assertTrue(formatOnSaveOptions.isFileTypeSelected(JavaFileType.INSTANCE))
    assertTrue(optimizeImportsOnSaveOptions.isFileTypeSelected(JavaFileType.INSTANCE))
    val wasFormatOnSaveEnabled = formatOnSaveOptions.isRunOnSaveEnabled
    val wasOptimizeImportsOnSaveEnabled = optimizeImportsOnSaveOptions.isRunOnSaveEnabled
    formatOnSaveOptions.isRunOnSaveEnabled = true
    optimizeImportsOnSaveOptions.isRunOnSaveEnabled = true
    try {
      return action()
    }
    finally {
      formatOnSaveOptions.isRunOnSaveEnabled = wasFormatOnSaveEnabled
      optimizeImportsOnSaveOptions.isRunOnSaveEnabled = wasOptimizeImportsOnSaveEnabled
    }
  }

  /**
   * Deletes `unusedMethod` from `test-module/Main.java` as the Qodana fix does,
   * saves through [FileDocumentManager.saveAllDocuments] with [AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY],
   * and waits for the actions on save.
   *
   * @return the text of the file on the disk
   */
  @Suppress("RAW_RUN_BLOCKING")
  private fun deleteMethodAndSaveAllDocumentsSynchronously(): String {
    val path = qodana.qodanaConfig.projectPath.resolve("test-module/Main.java")
    val document = invokeAndWaitIfNeeded {
      val file = VfsUtil.findFile(path, true)!!
      val psiFile = PsiManager.getInstance(qodana.project).findFile(file)!!
      WriteCommandAction.runWriteCommandAction(qodana.project) {
        PsiTreeUtil.findChildrenOfType(psiFile, PsiMethod::class.java).single { it.name == "unusedMethod" }.delete()
      }
      FileDocumentManager.getInstance().getDocument(file)!!
    }
    try {
      invokeAndWaitIfNeeded {
        document.putUserData(AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY, true)
        PsiDocumentManager.getInstance(qodana.project).commitAllDocuments()
        FileDocumentManager.getInstance().saveAllDocuments()
      }
      runBlocking {
        ActionsOnSaveManager.getInstance(qodana.project).awaitPendingActions()
      }
    }
    finally {
      document.putUserData(AsyncDocumentFormattingService.FORMAT_DOCUMENT_SYNCHRONOUSLY, null)
    }
    return path.readText()
  }

  private fun withNewIncorrectFormattingOutput(action: () -> Unit) {
    System.setProperty(QODANA_ENABLE_NEW_INCORRECT_FORMATTING_OUTPUT_PROPERTY, "true")
    action()
    System.clearProperty(QODANA_ENABLE_NEW_INCORRECT_FORMATTING_OUTPUT_PROPERTY)
  }
}

private val ACTION_ON_SAVE_EP = ExtensionPointName<ActionsOnSaveFileDocumentManagerListener.ActionOnSave>("com.intellij.actionOnSave")

private const val UNUSED_IMPORT = "import java.util.ArrayList;"

/** Formats a Java file to the same text, as gofmt does with a formatted file. */
private class SameTextFormatter : AsyncDocumentFormattingService() {
  val calls = AtomicInteger()

  override fun getFeatures(): Set<FormattingService.Feature> = emptySet()
  override fun canFormat(file: PsiFile): Boolean = file.language == JavaLanguage.INSTANCE
  override fun getNotificationGroupId(): String = "Test formatting"
  override fun getName(): String = "Same-text formatter"

  override fun createFormattingTask(request: AsyncFormattingRequest): FormattingTask {
    val text = request.documentText
    return object : FormattingTask {
      override fun cancel(): Boolean = true
      override fun isRunUnderProgress(): Boolean = true
      override fun run() {
        calls.incrementAndGet()
        request.onTextReady(text)
      }
    }
  }
}

/** Appends [MARKER] after a delay on its own thread, as a slow external formatter does. */
private class SlowAppendingFormatter(private val supportsSynchronousFormatting: Boolean = true) : AsyncDocumentFormattingService() {
  val calls = AtomicInteger()

  override fun supportsSynchronousFormatting(): Boolean = supportsSynchronousFormatting

  override fun getFeatures(): Set<FormattingService.Feature> = emptySet()
  override fun canFormat(file: PsiFile): Boolean = file.language == JavaLanguage.INSTANCE
  override fun getNotificationGroupId(): String = "Test formatting"
  override fun getName(): String = "Slow appending formatter"

  override fun createFormattingTask(request: AsyncFormattingRequest): FormattingTask {
    val text = request.documentText
    return object : FormattingTask {
      override fun cancel(): Boolean = true
      override fun isRunUnderProgress(): Boolean = true
      override fun run() {
        calls.incrementAndGet()
        Thread.sleep(FORMATTING_DELAY_MS)
        request.onTextReady(if (text.endsWith(MARKER)) text else text + MARKER)
      }
    }
  }

  companion object {
    const val MARKER = "// formatted\n"
    const val FORMATTING_DELAY_MS = 1000L
  }
}

/** Deletes `unusedMethod` and formats the document with [SlowAppendingFormatter], as a fix with its own formatting does. */
private class DeleteMethodAndFormatGlobalSimpleInspectionTool : TestGlobalSimpleInspectionTool() {
  override fun createFixes(): Array<LocalQuickFix> = arrayOf(DeleteMethodAndFormatQuickFix())
}

private class DeleteMethodAndFormatQuickFix : LocalQuickFix {
  override fun getFamilyName() = "Delete method and format"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val psiFile = descriptor.psiElement.containingFile
    PsiTreeUtil.findChildrenOfType(psiFile, PsiMethod::class.java).single { it.name == "unusedMethod" }.delete()
    val document = psiFile.viewProvider.document!!
    PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(document)
    val range = TextRange(0, document.textLength)
    val context = FormattingContext.create(psiFile, range, CodeStyle.getSettings(psiFile), FormattingMode.REFORMAT)
    val formatter = FormattingService.EP_NAME.extensionList.filterIsInstance<SlowAppendingFormatter>().single()
    formatter.formatDocument(document, listOf(range), context, false, false)
  }
}

/** Deletes the method `unusedMethod`, which is the only user of an import. */
private class DeleteMethodGlobalSimpleInspectionTool : TestGlobalSimpleInspectionTool() {
  override fun createFixes(): Array<LocalQuickFix> = arrayOf(DeleteMethodQuickFix())
}

private class DeleteMethodQuickFix : PsiUpdateModCommandQuickFix() {
  override fun getFamilyName() = "Delete method"

  override fun applyFix(project: Project, element: PsiElement, updater: ModPsiUpdater) {
    val method = PsiTreeUtil.findChildrenOfType(element.containingFile, PsiMethod::class.java).single { it.name == "unusedMethod" }
    method.delete()
  }
}

/**
 * Changes the document and calls [FileDocumentManager.saveAllDocuments] on its first call, as a Go module reload does.
 * Then [ActionsOnSaveManager] calls it a second time, and the second call takes [MANAGER_ACTION_DURATION].
 */
private class SaveAllDocumentsActionOnSave : ActionsOnSaveFileDocumentManagerListener.DocumentUpdatingActionOnSave() {
  val calls = AtomicInteger()

  @Volatile
  var managerActionFinished = false

  override val presentableName: String = "Save-all action"
  override fun isEnabledForProject(project: Project): Boolean = true

  override suspend fun updateDocument(project: Project, document: Document) {
    if (calls.incrementAndGet() == 1) {
      writeCommandAction(project, presentableName) { document.insertString(0, CHANGE) }
      withContext(Dispatchers.EDT) {
        writeIntentReadAction { FileDocumentManager.getInstance().saveAllDocuments() }
      }
    }
    else {
      delay(MANAGER_ACTION_DURATION)
      managerActionFinished = true
    }
  }

  companion object {
    const val CHANGE = "// changed by other code\n"
    val MANAGER_ACTION_DURATION = 3.seconds
  }
}

/**
 * Changes [otherFile] and calls [FileDocumentManager.saveAllDocuments] on each call, which starts the actions on save again.
 * It stops when the test sets [stopped], so that the test can wait for the remaining actions on save.
 */
private class RestartingActionOnSave(private val otherFile: Path) :
  ActionsOnSaveFileDocumentManagerListener.DocumentUpdatingActionOnSave() {
  val calls = AtomicInteger()
  val stopped = AtomicBoolean()

  override val presentableName: String = "Restarting action"
  override fun isEnabledForProject(project: Project): Boolean = true

  override suspend fun updateDocument(project: Project, document: Document) {
    calls.incrementAndGet()
    if (stopped.get()) return
    withContext(Dispatchers.EDT) {
      writeIntentReadAction {
        val otherDocument = FileDocumentManager.getInstance().getDocument(VfsUtil.findFile(otherFile, true)!!)!!
        WriteCommandAction.runWriteCommandAction(project) { otherDocument.insertString(0, "// restarted\n") }
        FileDocumentManager.getInstance().saveAllDocuments()
      }
    }
  }
}

private open class TestGlobalSimpleInspectionTool : GlobalSimpleInspectionTool() {
  protected open fun createFixes(): Array<LocalQuickFix> = arrayOf(AddCommentQuickFix())

  override fun getShortName(): String {
    return "testGlobalSimpleInspectionName"
  }

  override fun getGroupDisplayName(): String {
    return "testGroup"
  }

  override fun checkFile(psiFile: PsiFile,
                         manager: InspectionManager,
                         problemsHolder: ProblemsHolder,
                         context: GlobalInspectionContext,
                         processor: ProblemDescriptionsProcessor) {
    val fileText = psiFile.text
    if (!fileText.startsWith("// test")) {
      problemsHolder.registerProblem(
        psiFile,
        "The file does not start with '// test' comment",
        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
        TextRange(0, 0),
        *createFixes()
      )
    }
  }
}

private class AddCommentQuickFix: PsiUpdateModCommandQuickFix() {
  override fun getFamilyName() = "Add blank line"

  override fun applyFix(project: Project, element: PsiElement, updater: ModPsiUpdater) {
    ThreadingAssertions.assertBackgroundThread()
    ThreadingAssertions.assertReadAccess()
    val file = element.containingFile
    if (file != null) {
      file.viewProvider.document?.insertString(0, "// test\n")
    }
  }
}

private class ChooseActionGlobalSimpleInspectionTool : TestGlobalSimpleInspectionTool() {
  override fun createFixes(): Array<LocalQuickFix> = arrayOf(ChooseAddCommentQuickFix())
}

private class OutdatedFixFirstGlobalSimpleInspectionTool : TestGlobalSimpleInspectionTool() {
  override fun createFixes(): Array<LocalQuickFix> = arrayOf(OutdatedTextQuickFix(), AddCommentQuickFix())
}

private class UnavailableFixFirstGlobalSimpleInspectionTool : TestGlobalSimpleInspectionTool() {
  override fun createFixes(): Array<LocalQuickFix> = arrayOf(LocalQuickFix.from(UnavailableAction())!!, AddCommentQuickFix())
}

private class NonModCommandGlobalSimpleInspectionTool : TestGlobalSimpleInspectionTool() {
  override fun createFixes(): Array<LocalQuickFix> = arrayOf(NonModCommandAddCommentQuickFix())
}

private class ChooseAddCommentQuickFix : ModCommandQuickFix() {
  override fun getFamilyName() = "Choose how to add comment"

  override fun perform(project: Project, descriptor: ProblemDescriptor): ModCommand {
    val file = descriptor.psiElement.containingFile
    return ModCommand.chooseAction("Add comment", ModCommandAction.of("Add comment") {
      ThreadingAssertions.assertBackgroundThread()
      ModUpdateFileText(file.virtualFile, file.text, "// test: chosen action\n" + file.text, emptyList())
    })
  }
}

private class OutdatedTextQuickFix : ModCommandQuickFix() {
  override fun getFamilyName() = "Outdated fix"

  override fun perform(project: Project, descriptor: ProblemDescriptor): ModCommand {
    val file = descriptor.psiElement.containingFile
    return ModUpdateFileText(file.virtualFile, "// outdated\n" + file.text, file.text, emptyList())
  }
}

private class UnavailableAction : ModCommandAction {
  override fun getFamilyName() = "Unavailable fix"

  override fun getPresentation(context: ActionContext): Presentation? = null

  override fun perform(context: ActionContext): ModCommand = throw AssertionError("Unavailable fix must not be performed")
}

private class NonModCommandAddCommentQuickFix : LocalQuickFix {
  override fun getFamilyName() = "Add comment without ModCommand"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    ThreadingAssertions.assertEventDispatchThread()
    ThreadingAssertions.assertWriteAccess()
    descriptor.psiElement.containingFile.viewProvider.document?.insertString(0, "// test: non-ModCommand fix\n")
  }
}

/** Reports each PNG file the way Android Lint reports a problem on a binary file. */
private class BinaryFileGlobalInspectionTool : GlobalInspectionTool() {
  override fun getShortName(): String = "testBinaryFileInspectionName"

  override fun getGroupDisplayName(): String = "testGroup"

  override fun runInspection(scope: AnalysisScope,
                             manager: InspectionManager,
                             globalContext: GlobalInspectionContext,
                             processor: ProblemDescriptionsProcessor) {
    scope.accept { virtualFile ->
      if (virtualFile.extension == "png") {
        val psiFile = PsiManager.getInstance(manager.project).findFile(virtualFile)
        if (psiFile is PsiBinaryFile) {
          processor.addProblemElement(globalContext.refManager.getReference(psiFile), BinaryFileProblemDescriptor(psiFile))
        }
      }
      true
    }
  }
}

/** A copy of the Android Lint descriptor for a binary file. It has no text range and line 0. */
private class BinaryFileProblemDescriptor(private val file: PsiFile) : ProblemDescriptor {
  override fun getPsiElement(): PsiElement = file

  override fun getStartElement(): PsiElement = file

  override fun getEndElement(): PsiElement = file

  override fun getTextRangeInElement(): TextRange = TextRange(0, 0)

  override fun getLineNumber(): Int = 0

  override fun getHighlightType(): ProblemHighlightType = ProblemHighlightType.GENERIC_ERROR_OR_WARNING

  override fun isAfterEndOfLine(): Boolean = false

  override fun setTextAttributes(key: TextAttributesKey?) {}

  override fun getProblemGroup(): ProblemGroup? = null

  override fun setProblemGroup(problemGroup: ProblemGroup?) {}

  override fun showTooltip(): Boolean = false

  override fun getDescriptionTemplate(): String = "Binary file problem"

  override fun getFixes(): Array<QuickFix<*>> = QuickFix.EMPTY_ARRAY
}
