package com.intellij.protobuf.python

import com.intellij.codeInsight.navigation.actions.GotoDeclarationAction
import com.intellij.protobuf.gencodeutils.GotoExpectationMarker
import com.intellij.psi.util.PsiUtilCore
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.python.fixtures.pyTestModuleFixture
import com.jetbrains.python.fixtures.pyTestProjectFixture
import com.jetbrains.python.psi.PyExpression
import org.junit.jupiter.api.Test

@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/protobuf/protoeditor-python/testData")
class PbPythonGotoDeclarationTest {
  companion object {
    private val projectFixture = pyTestProjectFixture()
    private val moduleFixture = projectFixture.pyTestModuleFixture()
  }

  private val pb by pbPythonFixture(moduleFixture)

  @Test
  fun testAll(): Unit = doTestGotoDeclaration("all_goto_declaration.py.test")

  @Test
  fun testStarImport(): Unit = doTestGotoDeclaration("all_goto_declaration_star_import.py.test")

  private fun doTestGotoDeclaration(testFile: String) = pb.runWithGeneratedPb("all.proto") { context ->
    pb.configureUser(testFile, context)

    pb.testExpectations(GotoExpectationMarker::parseExpectations) { expectation, lineNumber ->
      val expr = PsiUtilCore.getElementAtOffset(pb.fixture.file, pb.fixture.caretOffset).parentOfType<PyExpression>()
                 ?: error("No Python expression found at line $lineNumber")

      val gotoTargets = GotoDeclarationAction.findAllTargetElements(
        pb.fixture.project,
        pb.fixture.editor,
        pb.fixture.caretOffset,
      )

      expectation.checkGotoTargets(expr.text, gotoTargets, lineNumber)
    }
  }
}
