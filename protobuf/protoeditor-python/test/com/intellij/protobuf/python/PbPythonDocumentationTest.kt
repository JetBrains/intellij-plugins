package com.intellij.protobuf.python

import com.intellij.idea.TestFor
import com.intellij.lang.documentation.ide.IdeDocumentationTargetProvider
import com.intellij.openapi.application.readAction
import com.intellij.openapi.progress.runBlockingMaybeCancellable
import com.intellij.platform.backend.documentation.DocumentationTarget
import com.intellij.platform.backend.documentation.impl.computeDocumentationBlocking
import com.intellij.platform.backend.documentation.impl.resolveLinkToTarget
import com.intellij.protobuf.python.documentation.PbPythonDocumentationLinkHandler
import com.intellij.protobuf.python.documentation.PbPythonDocumentationTarget
import com.intellij.protobuf.python.documentation.PbPythonDocumentationTargetProvider
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.python.fixtures.pyTestModuleFixture
import com.jetbrains.python.fixtures.pyTestProjectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/protobuf/protoeditor-python/testData")
@TestFor(
  issues = ["PY-92223"],
  classes = [PbPythonDocumentationTargetProvider::class, PbPythonDocumentationTarget::class, PbPythonDocumentationLinkHandler::class]
)
class PbPythonDocumentationTest {
  companion object {
    private val projectFixture = pyTestProjectFixture()
    private val moduleFixture = projectFixture.pyTestModuleFixture()
  }

  private val pb by pbPythonFixture(moduleFixture)

  @Test
  fun testMessageCall(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    val html = documentationAt(context, "SomeMessage(<caret>)")

    assertContainsAll(html, "message", "SomeMessage", "This text is an example of a multi-line comment.", "all.proto")
  }

  @Test
  fun testKeywordArgument(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    val html = documentationAt(context, "SomeMessage(some_<caret>enum=None)")

    assertContainsAll(html, "some_enum", ">SomeEnum</a>")
    assertFalse("message" in html, html)
  }

  @Test
  fun testFieldAccess(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    val html = documentationAt(context, "SomeMessage().scalar_<caret>types_message")

    assertContainsAll(html, "scalar_types_message", ">ScalarTypesMessage</a>")
  }

  @Test
  fun testFieldAssignmentShowsPythonAndProtoDocumentation(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    val html = documentationAt(context, """
      msg = SomeMessage()
      msg.some_<caret>enum = 1
    """.trimIndent())

    assertContainsAll(html, "<hr>", "some_enum", ">SomeEnum</a>")
  }

  @Test
  fun testNestedEnumComment(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    val html = documentationAt(context, "SomeMessage.Nested_<caret>Enum")

    assertContainsAll(html, "enum", "NESTED_ENUM_VALUE_1", "This is an example of a single-line comment")
  }

  @Test
  fun testOneofFieldsRenderedOnce(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    val html = documentationAt(context, "SomeMessage(<caret>)")

    assertContainsAll(html, "test_oneof")
    assertEquals(1, Regex("oneof_string").findAll(html).count(), html)
  }

  @Test
  fun testTypeLinkResolvesToReferencedSymbol(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    val target = documentationTargetAt(context, "SomeMessage(some_<caret>enum=None)")
    val html = checkNotNull(computeDocumentationBlocking(target.createPointer())).html
    val link = checkNotNull(Regex("""href=['"](psi_element://[^'"]+)['"]>SomeEnum<""").find(html)) { html }.groupValues[1]

    val linkedTarget = runBlockingMaybeCancellable { resolveLinkToTarget(target.createPointer(), link) }
    val linkedHtml = checkNotNull(computeDocumentationBlocking(checkNotNull(linkedTarget) { link })).html

    assertContainsAll(linkedHtml, "enum", "ENUM_VALUE_ALIAS")
  }

  private fun documentationAt(context: GeneratedProtoContext, code: String): String {
    val target = documentationTargetAt(context, code)
    return checkNotNull(computeDocumentationBlocking(target.createPointer())) { "No documentation for $target" }.html
  }

  private fun documentationTargetAt(context: GeneratedProtoContext, code: String): DocumentationTarget {
    pb.fixture.configureByText("test.py", "from ${context.importName} import SomeMessage\n$code")
    val targets = runBlockingMaybeCancellable {
      readAction {
        IdeDocumentationTargetProvider.getInstance(pb.fixture.project).documentationTargets(pb.fixture.editor, pb.fixture.file, pb.fixture.caretOffset)
      }
    }
    return checkNotNull(targets.firstOrNull { it is PbPythonDocumentationTarget }) { "No Protobuf documentation target in $targets" }
  }

  private fun assertContainsAll(html: String, vararg expected: String) {
    for (text in expected) {
      assertTrue(text in html, "Expected '$text' in:\n$html")
    }
  }
}
