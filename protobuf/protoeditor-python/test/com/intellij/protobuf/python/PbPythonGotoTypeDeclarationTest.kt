package com.intellij.protobuf.python

import com.intellij.codeInsight.navigation.actions.GotoTypeDeclarationAction
import com.intellij.protobuf.gencodeutils.GotoExpectationMarker
import com.intellij.psi.PsiElement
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
class PbPythonGotoTypeDeclarationTest {
  companion object {
    private val projectFixture = pyTestProjectFixture()
    private val moduleFixture = projectFixture.pyTestModuleFixture()
  }

  private val pb by pbPythonFixture(moduleFixture)

  @Test
  fun testAll(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.configureUser("all_goto_type.py.test", context)

    pb.testExpectations(GotoExpectationMarker::parseExpectations) { expectation, lineNumber ->
      val expr = PsiUtilCore.getElementAtOffset(pb.fixture.file, pb.fixture.caretOffset).parentOfType<PyExpression>()
                 ?: error("No Python expression found at line $lineNumber")

      val gotoTargets = GotoTypeDeclarationAction.findSymbolTypes(pb.fixture.editor, pb.fixture.caretOffset)
                          ?.filterNotNull()
                          ?.toTypedArray()
                        ?: PsiElement.EMPTY_ARRAY

      expectation.checkGotoTargets(expr.text, gotoTargets, lineNumber)
    }
  }
}
