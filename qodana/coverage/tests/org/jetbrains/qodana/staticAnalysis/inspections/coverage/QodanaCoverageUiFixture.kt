package org.jetbrains.qodana.staticAnalysis.inspections.coverage

import com.intellij.coverage.CoverageDataAnnotationsManager
import com.intellij.coverage.CoverageDataManager
import com.intellij.coverage.CoverageDataManagerImpl
import com.intellij.coverage.CoverageEditorAnnotatorImpl
import com.intellij.coverage.CoverageSuiteListener
import com.intellij.coverage.CoverageSuitesBundle
import com.intellij.coverage.view.CoverageViewManager
import com.intellij.coverage.view.CoverageViewTreeStructure
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.writeIntentReadAction
import com.intellij.openapi.editor.colors.CodeInsightColors
import com.intellij.openapi.editor.impl.EditorImpl
import com.intellij.openapi.editor.markup.FillingLineMarkerRenderer
import com.intellij.openapi.editor.markup.RangeHighlighter
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.rt.coverage.data.LineCoverage
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestApplicationManager
import com.intellij.testFramework.common.runAllSuspend
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import com.intellij.toolWindow.ToolWindowHeadlessManagerImpl
import com.intellij.ui.tree.StructureTreeModel
import com.intellij.util.concurrency.Invoker
import com.intellij.util.io.await
import com.intellij.util.ui.tree.TreeUtil
import com.jetbrains.qodana.sarif.model.SarifReport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.jetbrains.annotations.TestOnly
import org.jetbrains.concurrency.await
import org.jetbrains.qodana.coverage.CHANGED_LINES_ARTIFACT_ID
import org.jetbrains.qodana.coverage.CHANGED_LINES_FILE_NAME
import org.jetbrains.qodana.coverage.ChangedLinesMetaDataArtifact
import org.jetbrains.qodana.coverage.CoverageMetaDataArtifact
import org.jetbrains.qodana.highlight.QodanaHighlightedReportService
import org.jetbrains.qodana.report.AggregatedReportMetadata
import org.jetbrains.qodana.report.BannerContentProvider
import org.jetbrains.qodana.report.BrowserViewProvider
import org.jetbrains.qodana.report.LoadedReport
import org.jetbrains.qodana.report.NoProblemsContentProvider
import org.jetbrains.qodana.report.NotificationCallback
import org.jetbrains.qodana.report.ReportDescriptor
import org.jetbrains.qodana.report.ReportMetadata
import org.jetbrains.qodana.report.ValidatedSarif
import java.nio.file.Path
import kotlin.time.Duration.Companion.seconds

/**
 * Creates a [QodanaCoverageUiFixture] on the project of [projectFixture].
 * [sourceClass] is the directory of the test data of the coverage inspection test, for example `JvmCoverageInspectionTest`.
 * The fixture takes the coverage artifacts from there.
 * Create [projectFixture] with [qodanaCoverageProjectFixture] on `<sourceClass>/sources`.
 * Declare the result as an instance property, so that each test gets its own fixture.
 *
 * Before the test, the fixture creates `CoverageListenerService`, so that it follows the highlighted report,
 * and registers the coverage tool window. After the test, it unregisters the tool window,
 * cleans up the project as for the next light test, for example it closes the editors, and disposes [QodanaCoverageUiFixture.testRootDisposable].
 */
@TestOnly
fun qodanaCoverageUiFixture(projectFixture: TestFixture<Project>, sourceClass: String): TestFixture<QodanaCoverageUiFixture> =
  testFixture("qodanaCoverageUiFixture") {
    val project = projectFixture.init()
    val fixture = QodanaCoverageUiFixture(project, sourceClass)
    fixture.setUp()
    initialized(fixture) {
      fixture.tearDown()
    }
  }

/**
 * Loads a coverage report of Qodana in the IDE, and checks the coverage tool window and the editor gutter.
 * Create it with [qodanaCoverageUiFixture]. Call the members from the test thread, not from the EDT.
 */
@TestOnly
class QodanaCoverageUiFixture internal constructor(val project: Project, private val sourceClass: String) {
  private companion object {
    private val COVERAGE_DATA_TIMEOUT = 60.seconds
  }

  /**
   * The test data directory of the Qodana core tests.
   */
  val testData: Path get() = QodanaCoverageInspectionFixture.TEST_DATA

  /**
   * The disposable of the test. The fixture disposes it after the test, before the project closes.
   */
  val testRootDisposable: Disposable = Disposer.newDisposable("QodanaCoverageUiFixture")

  val manager: CoverageDataManagerImpl
    get() = CoverageDataManager.getInstance(project) as CoverageDataManagerImpl

  internal fun setUp() {
    // Force-create the listener so it subscribes to the highlighted-report state before we drive it.
    CoverageListenerService.getInstance(project)
    val toolWindowManager = ToolWindowManager.getInstance(project) as ToolWindowHeadlessManagerImpl
    toolWindowManager.doRegisterToolWindow(CoverageViewManager.TOOLWINDOW_ID)
  }

  internal suspend fun tearDown() {
    runAllSuspend(
      { Disposer.dispose(testRootDisposable) },
      {
        withContext(Dispatchers.EDT) {
          ToolWindowManager.getInstance(project).unregisterToolWindow(CoverageViewManager.TOOLWINDOW_ID)
        }
      },
      { TestApplicationManager.cleanUpProjectForNextTest(project) },
    )
  }

  /**
   * Copy a coverage artifact fixture to a temp file under the same name it would have once downloaded from the cloud,
   * and wrap it as a [CoverageMetaDataArtifact] keyed by [key].
   */
  fun coverageArtifact(scenario: String, fileName: String, key: String): CoverageMetaDataArtifact {
    val golden = testData.resolve(sourceClass).resolve(scenario).resolve("artifacts").resolve(fileName)
    return CoverageMetaDataArtifact(key, golden.toFile())
  }

  fun changedLinesArtifact(scenario: String): ChangedLinesMetaDataArtifact {
    val golden = testData.resolve(sourceClass).resolve(scenario).resolve("artifacts").resolve(CHANGED_LINES_FILE_NAME)
    return ChangedLinesMetaDataArtifact(CHANGED_LINES_ARTIFACT_ID, golden)
  }

  suspend fun highlightCoverageReport(metadata: Map<String, ReportMetadata>) {
    val dataCollected = CompletableDeferred<Unit>()
    manager.addSuiteListener(object : CoverageSuiteListener {
      override fun coverageDataCalculated(bundle: CoverageSuitesBundle) {
        dataCollected.complete(Unit)
      }
    }, testRootDisposable)
    QodanaHighlightedReportService.getInstance(project).highlightReport(CoverageReportDescriptorMock(metadata))
    withTimeout(COVERAGE_DATA_TIMEOUT) {
      dataCollected.await()
    }
  }

  suspend fun awaitGutterAnnotations(): Any? =
    CoverageDataAnnotationsManager.getInstance(project).allRequestsCompletion.await()

  suspend fun openFileInEditor(relativePath: String): VirtualFile {
    val file = readAction { projectFile(relativePath) }
    withContext(Dispatchers.EDT) {
      writeIntentReadAction { FileEditorManager.getInstance(project).openFile(file, true) }
    }
    awaitGutterAnnotations()
    return file
  }

  /**
   * The covered/uncovered line markers painted in the editor gutter for [relativePath], or `null` if none.
   * Lines are 1-based; values are [LineCoverage] bytes.
   */
  suspend fun gutterCoverage(relativePath: String): Map<Int, Byte>? = withContext(Dispatchers.EDT) {
    val file = projectFile(relativePath)
    val editor = FileEditorManager.getInstance(project).getEditors(file)
      .filterIsInstance<TextEditor>()
      .map { it.editor }
      .filterIsInstance<EditorImpl>()
      .firstOrNull() ?: return@withContext null
    val highlighters = editor.getUserData(CoverageEditorAnnotatorImpl.COVERAGE_HIGHLIGHTERS) ?: return@withContext null
    highlighters.associate { it.document.getLineNumber(it.startOffset) + 1 to coverageOf(it) }
  }

  suspend fun assertCoverageTree(bundle: CoverageSuitesBundle, expected: String) {
    CoverageViewManager.getInstance(project).stateBean.isShowOnlyModified = false
    val structure = CoverageViewTreeStructure(project, bundle)
    return withContext(Dispatchers.EDT) {
      val disposable = Disposer.newDisposable(testRootDisposable)
      try {
        val model = StructureTreeModel(structure, null, Invoker.forEventDispatchThread(disposable), disposable)
        val tree = writeIntentReadAction { javax.swing.JTree(model) }
        TreeUtil.promiseExpandAll(tree).await()
        PlatformTestUtil.assertTreeEqual(tree, expected)
      }
      finally {
        Disposer.dispose(disposable)
      }
    }
  }

  fun projectBasePath(): String = project.guessProjectDir()?.path ?: throw IllegalStateException("Project base path is not found")

  private fun projectFile(relativePath: String): VirtualFile =
    project.guessProjectDir()?.findFileByRelativePath(relativePath)
    ?: throw IllegalStateException("Project file $relativePath not found")

  private fun coverageOf(highlighter: RangeHighlighter): Byte =
    when ((highlighter.lineMarkerRenderer as FillingLineMarkerRenderer).getTextAttributesKey()) {
      CodeInsightColors.LINE_FULL_COVERAGE -> LineCoverage.FULL
      CodeInsightColors.LINE_PARTIAL_COVERAGE -> LineCoverage.PARTIAL
      CodeInsightColors.LINE_NONE_COVERAGE -> LineCoverage.NONE
      else -> error("Unexpected gutter highlighting")
    }

  private class CoverageReportDescriptorMock(private val metadata: Map<String, ReportMetadata>) : ReportDescriptor {
    override val isReportAvailableFlow: Flow<NotificationCallback?> = emptyFlow()
    override val browserViewProviderFlow: Flow<BrowserViewProvider> = emptyFlow()
    override val bannerContentProviderFlow: Flow<BannerContentProvider?> = emptyFlow()
    override val noProblemsContentProviderFlow: Flow<NoProblemsContentProvider> = emptyFlow()

    override suspend fun refreshReport(): ReportDescriptor = error("must not be invoked")

    override suspend fun loadReport(project: Project): LoadedReport =
      LoadedReport.Sarif(ValidatedSarif(SarifReport().withRuns(emptyList())), AggregatedReportMetadata(metadata), "")

    override fun hashCode(): Int = metadata.keys.hashCode()

    override fun equals(other: Any?): Boolean = other is CoverageReportDescriptorMock && other.metadata == metadata
  }
}
