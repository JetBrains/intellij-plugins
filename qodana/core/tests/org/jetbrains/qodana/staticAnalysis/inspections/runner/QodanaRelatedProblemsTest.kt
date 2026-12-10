package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.codeInsight.daemon.impl.RELATED_PROBLEMS_CHILD_HASH
import com.intellij.codeInsight.daemon.impl.RELATED_PROBLEMS_ROOT_HASH
import com.intellij.codeInsight.daemon.impl.withUserData
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.LocalInspectionToolSession
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.JavaElementVisitor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiIdentifier
import com.intellij.psi.PsiMethod
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.reinstantiateInspectionRelatedServices
import org.junit.jupiter.api.Test


@TestDataPath($$"$CONTENT_ROOT/testData/QodanaRunnerTest")
@TestApplication
class QodanaRelatedProblemsTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture)

  @Test
  fun testRelatedProblems() {

    val tool = RelatedProblemsTool()
    qodana.registerTool(tool)
    reinstantiateInspectionRelatedServices(qodana.project, qodana.testRootDisposable)
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:${tool.shortName}"),
      )
    }

    qodana.runAnalysis()
    qodana.assertSarifResults()
  }
}

private class RelatedProblemsTool : LocalInspectionTool() {
  override fun getShortName() = "tool"

  override fun getGroupDisplayName() = "test"

  override fun buildVisitor(holder: ProblemsHolder, isOnTheFly  : Boolean, session: LocalInspectionToolSession): PsiElementVisitor {
    return object : JavaElementVisitor() {
      override fun visitMethod(method: PsiMethod) {
        val element = method.getNameIdentifier()!!
        addRootProblem(element, holder)
        method.body?.statements?.forEach {
          addChildProblem(it, element.text, holder)
        }
      }
    }
  }

  private fun addRootProblem(element: PsiIdentifier, holder: ProblemsHolder) {
    val descriptor = holder.manager
      .createProblemDescriptor(element,
                               "Root problem",
                               false,
                               null,
                               ProblemHighlightType.GENERIC_ERROR_OR_WARNING)
      .withUserData {
        putUserData(RELATED_PROBLEMS_ROOT_HASH, element.text)
      }

    holder.registerProblem(descriptor)
  }

  private fun addChildProblem(element: PsiElement, hash: String, holder: ProblemsHolder) {
    val descriptor = holder.manager
      .createProblemDescriptor(element,
                               "Child problem",
                               false,
                               null,
                               ProblemHighlightType.GENERIC_ERROR_OR_WARNING)
      .withUserData {
        putUserData(RELATED_PROBLEMS_CHILD_HASH, hash)
      }

    holder.registerProblem(descriptor)
  }
}