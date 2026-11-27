package com.intellij.protobuf.python

import com.intellij.protobuf.gencodeutils.ParameterInfoExpectationMarker
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.python.fixtures.pyTestModuleFixture
import com.jetbrains.python.fixtures.pyTestProjectFixture
import org.junit.jupiter.api.Test

@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/protobuf/protoeditor-python/testData")
class PbPythonParameterInfoTest {
  companion object {
    private val projectFixture = pyTestProjectFixture()
    private val moduleFixture = projectFixture.pyTestModuleFixture()
  }

  private val pb by pbPythonFixture(moduleFixture)

  @Test
  fun test(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.configureUser("param_info.py.test", context)

    pb.testExpectations(ParameterInfoExpectationMarker::parseExpectations) { expectation, lineNumber ->
      val hintText = pb.fixture.parameterInfoAtCaret
                     ?: throw AssertionError("No parameter info found at line $lineNumber")

      expectation.checkParameterInfo(hintText, lineNumber)
    }
  }
}
