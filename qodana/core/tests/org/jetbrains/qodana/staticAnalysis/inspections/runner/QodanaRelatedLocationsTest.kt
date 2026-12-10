package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.codeInsight.daemon.impl.ProblemRelatedLocation
import com.intellij.codeInsight.daemon.impl.withRelatedLocations
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.LocalInspectionToolSession
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.JavaElementVisitor
import com.intellij.psi.PsiElementVisitor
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
class QodanaRelatedLocationsTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture)

  @Test
  fun testRelatedLocations() {

    val tool = TestInspectionTool()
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

private class TestInspectionTool : LocalInspectionTool() {
  override fun getShortName(): String {
    return "testName"
  }

  override fun getGroupDisplayName(): String {
    return "test"
  }

  override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean, session: LocalInspectionToolSession): PsiElementVisitor {
    return object : JavaElementVisitor() {
      override fun visitMethod(method: PsiMethod) {
        val element = method.getNameIdentifier()!!
        val descriptor = holder.manager
          .createProblemDescriptor(element,
                                   "Test problem",
                                   false,
                                   null,
                                   ProblemHighlightType.GENERIC_ERROR_OR_WARNING)
          .withRelatedLocations(listOf(ProblemRelatedLocation(element, element, "Not related at all")))

        holder.registerProblem(descriptor)
      }
    }
  }
}