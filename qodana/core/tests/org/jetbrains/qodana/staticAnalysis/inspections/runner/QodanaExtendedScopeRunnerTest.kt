package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.registry.QodanaRegistry.INSPECTION_VETO_ENABLE_KEY
import org.jetbrains.qodana.registry.QodanaRegistry.SCOPE_EXTENDING_ENABLE_KEY
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaScriptConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.SkipResultStrategy
import org.jetbrains.qodana.staticAnalysis.scopes.InspectionToolScopeExtender
import org.jetbrains.qodana.staticAnalysis.scopes.QodanaScopeExtenderProvider
import org.jetbrains.qodana.staticAnalysis.script.scoped.REVERSE_SCOPED_SCRIPT_NAME
import org.jetbrains.qodana.staticAnalysis.script.scoped.SCOPED_BASELINE_PROPERTY
import org.jetbrains.qodana.staticAnalysis.script.scoped.SCOPE_ARG
import org.jetbrains.qodana.staticAnalysis.script.scoped.STAGE_ARG
import org.jetbrains.qodana.staticAnalysis.script.scoped.Stage
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.readText
import kotlin.io.path.writeText

@TestDataPath($$"$CONTENT_ROOT/testData/QodanaExtendedScopeRunnerTest")
@TestApplication
class QodanaExtendedScopeRunnerTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    val registryValue = Registry.get(SCOPE_EXTENDING_ENABLE_KEY)
    registryValue.setValue(true)
    Disposer.register(qodana.testRootDisposable) {
      registryValue.resetToDefault()
    }
    InspectionToolScopeExtender.EP_NAME.point.registerExtension(InspectionToolScopeExtenderMock, qodana.testRootDisposable)
    QodanaScopeExtenderProvider.EP_NAME.point.registerExtension(QodanaScopeExtenderProviderMock, qodana.testRootDisposable)
  }

  @Test
  fun `testScoped-script-with-extended-scope`() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")
    scope.writeText("""
      {
        "files" : [{
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        }]
      }
    """.trimIndent())
    runReverseScopedScript(scope, Stage.NEW)
  }

  @Test
  fun `testScoped-script-old-stage-empty-extended-scope`() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")
    scope.writeText("""
      {
        "files" : [{
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        }]
      }
    """.trimIndent())
    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      runReverseScopedScript(scope, Stage.OLD)
    }
    finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }

  @Test
  fun `testScoped-script-old-stage-with-extended-scope`() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")
    scope.writeText("""
      {
        "files" : [{
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        }],
        "extendedFiles":[{
          "path":"test-module/B.java",
          "extenders":["InspectionToolScopeExtenderMock"]
        }]
      }
    """.trimIndent())
    try {
      System.setProperty(SCOPED_BASELINE_PROPERTY, "test-module/baseline.sarif.json")
      runReverseScopedScript(scope, Stage.OLD)
    }
    finally {
      System.clearProperty(SCOPED_BASELINE_PROPERTY)
    }
  }

  @Test
  fun `testScoped-script-with-vetoed-inspection-disabled-by-default`() {
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")
    writeScopeWithVetoTrigger(scope)
    runReverseScopedScript(scope, Stage.NEW)
  }

  @Test
  fun `testScoped-script-with-vetoed-inspection`() {
    enableInspectionVeto()
    val scope = qodana.qodanaConfig.projectPath.resolve("scope")
    writeScopeWithVetoTrigger(scope)
    runReverseScopedScript(scope, Stage.NEW)
  }

  private fun enableInspectionVeto() {
    val registryValue = Registry.get(INSPECTION_VETO_ENABLE_KEY)
    registryValue.setValue(true)
    Disposer.register(qodana.testRootDisposable) {
      registryValue.resetToDefault()
    }
  }

  private fun writeScopeWithVetoTrigger(scope: Path) {
    scope.writeText("""
      {
        "files" : [{
          "path" : "test-module/A.java",
          "added" : [ ],
          "deleted" : [ ]
        }, {
          "path" : "$VETO_TRIGGER_FILE",
          "added" : [ ],
          "deleted" : [ ]
        }]
      }
    """.trimIndent())
  }

  private fun runReverseScopedScript(scope: Path, stage: Stage) {
    qodana.updateQodanaConfig {
      it.copy(
        script = QodanaScriptConfig(REVERSE_SCOPED_SCRIPT_NAME, mapOf(
          SCOPE_ARG to scope.toString(),
          STAGE_ARG to stage.name
        )),
        profile = QodanaProfileConfig.named("qodana.single:ConstantValue"),
        skipResultStrategy = SkipResultStrategy.ANY,
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()

    val expectedScope = qodana.getTestDataPath("scope.json").absolutePathString()
    PlatformTestUtil.assertSameLinesWithFile(expectedScope, scope.readText().trimIndent())
  }
}

object QodanaScopeExtenderProviderMock : QodanaScopeExtenderProvider {
  const val INSPECTION_NAME = "ConstantValue"
  override val name: String
    get() = InspectionToolScopeExtenderMock.name

  override fun isApplicable(inspectionId: String): Boolean {
    return inspectionId == INSPECTION_NAME
  }
}

private val VETO_TRIGGER_FILE: Path = Path.of("qodanaInspectionVetoer.trigger")

object InspectionToolScopeExtenderMock : InspectionToolScopeExtender {
  override val name: String
    get() = javaClass.simpleName

  private val extendingMap: Map<String, String> = mapOf(
    "A.java" to "B.java",
    "B.java" to "C.java"
  )

  override suspend fun extendScope(
    virtualFile: VirtualFile,
    project: Project,
    acceptedFiles: Map<VirtualFile, Set<String>>,
  ): List<VirtualFile> {
    val fileName = extendingMap[virtualFile.name] ?: return emptyList()
    return listOfNotNull(project.guessProjectDir()?.findChild(fileName))
  }

  override fun shouldVeto(changedPaths: Set<Path>, project: Project): Boolean = VETO_TRIGGER_FILE in changedPaths
}
