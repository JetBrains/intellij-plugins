package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.codeInspection.GlobalInspectionContext
import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ex.ExternalAnnotatorBatchInspection
import com.intellij.openapi.application.readAction
import com.intellij.openapi.progress.runBlockingCancellable
import com.intellij.psi.JavaRecursiveElementVisitor
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiMethod
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test

@TestApplication
class QodanaExternalAnnotatorBatchInspectionsTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture)

  @Test
  fun testSeveralProblemsLocalInspection() {
    qodana.registerTool(LocalTestTool)
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:${LocalTestTool.shortName}"),
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }
}

private object LocalTestTool : LocalInspectionTool(), ExternalAnnotatorBatchInspection {
  override fun getGroupDisplayName() = "test"
  override fun getShortName() = "localTest"
  override fun checkFile(file: PsiFile, context: GlobalInspectionContext, manager: InspectionManager): Array<ProblemDescriptor> {
    val problems = mutableListOf<ProblemDescriptor>()
    runBlockingCancellable {
      readAction {
        file.accept(object : JavaRecursiveElementVisitor() {
          override fun visitMethod(method: PsiMethod) {
            problems.add(manager.createProblemDescriptor(method,
                                                         "test",
                                                         false,
                                                         emptyArray(),
                                                         ProblemHighlightType.ERROR))
          }
        })
      }
    }
    return problems.toTypedArray()
  }
}