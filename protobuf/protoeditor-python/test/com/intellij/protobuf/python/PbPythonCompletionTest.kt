package com.intellij.protobuf.python

import com.intellij.protobuf.gencodeutils.CompletionExpectationMarker
import com.intellij.psi.util.PsiUtilCore
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.python.fixtures.pyTestModuleFixture
import com.jetbrains.python.fixtures.pyTestProjectFixture
import org.junit.jupiter.api.Test

@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/protobuf/protoeditor-python/testData")
class PbPythonCompletionTest {
  companion object {
    private val projectFixture = pyTestProjectFixture()
    private val moduleFixture = projectFixture.pyTestModuleFixture()
  }

  private val pb by pbPythonFixture(moduleFixture)

  @Test
  fun testAll(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.configureUser("all_completion.py.test", context)

    pb.testExpectations(CompletionExpectationMarker::parseExpectations) { expectation, lineNumber ->
      val items = pb.fixture.completeBasic()
      val completions = if (items == null) {
        // The only completion is already auto-completed
        listOf(PsiUtilCore.getElementAtOffset(pb.fixture.file, pb.fixture.caretOffset - 1).text)
      }
      else {
        pb.fixture.lookupElementStrings.orEmpty()
      }

      expectation.checkCompletions(completions, lineNumber)
    }
  }
}
