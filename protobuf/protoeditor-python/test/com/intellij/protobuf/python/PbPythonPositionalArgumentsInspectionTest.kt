package com.intellij.protobuf.python

import com.intellij.idea.TestFor
import com.intellij.protobuf.python.inspection.PbMessagePositionalArgumentsNotAllowedInspection
import com.intellij.protobuf.python.inspection.quickfix.ConvertToKeywordArgumentsQuickFix
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndGet
import com.jetbrains.python.fixtures.pyTestModuleFixture
import com.jetbrains.python.fixtures.pyTestProjectFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/protobuf/protoeditor-python/testData")
@TestFor(issues = ["PY-92222"], classes = [PbMessagePositionalArgumentsNotAllowedInspection::class, ConvertToKeywordArgumentsQuickFix::class])
class PbPythonPositionalArgumentsInspectionTest {
  private val pb by pbPythonFixture(moduleFixture)

  @BeforeEach
  fun setUp() {
    pb.fixture.enableInspections(PbMessagePositionalArgumentsNotAllowedInspection::class.java)
  }

  @Test
  fun testHighlighting(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.configureUser("positional_arguments_inspection.py.test", context)
    pb.fixture.checkHighlighting()
  }

  @Test
  fun testQuickFixConvertsAllPositionalArguments(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.fixture.configureByText("test.py", """
      from ${context.importName} import SomeMessage
      SomeMessage(<caret>1, 2, oneof_message=SomeMessage())
    """.trimIndent())

    runInEdtAndGet { pb.fixture.launchAction(QUICK_FIX_TEXT) }

    pb.fixture.checkResult("""
      from ${context.importName} import SomeMessage
      SomeMessage(scalar_types_message=1, some_enum=2, oneof_message=SomeMessage())
    """.trimIndent())
  }

  @Test
  fun testNoQuickFixWhenFieldIsAlreadyPassed(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.fixture.configureByText("test.py", """
      from ${context.importName} import SomeMessage
      SomeMessage(<caret>1, scalar_types_message=None)
    """.trimIndent())

    assertThat(pb.fixture.filterAvailableIntentions(QUICK_FIX_TEXT)).isEmpty()
  }

  @Test
  fun testNoQuickFixWhenArgumentsExceedFields(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.fixture.configureByText("test.py", """
      from ${context.importName} import SomeMessage
      SomeMessage.Nested_Message(<caret>"a", "b")
    """.trimIndent())

    assertThat(pb.fixture.filterAvailableIntentions(QUICK_FIX_TEXT)).isEmpty()
  }

  companion object {
    private val projectFixture = pyTestProjectFixture()
    private val moduleFixture = projectFixture.pyTestModuleFixture()
    private val QUICK_FIX_TEXT = PbPythonBundle.message("quickfix.convert.to.keyword.arguments")
  }
}
