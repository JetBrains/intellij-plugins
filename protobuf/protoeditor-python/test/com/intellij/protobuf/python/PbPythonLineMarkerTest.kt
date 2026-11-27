package com.intellij.protobuf.python

import com.intellij.codeInsight.daemon.LineMarkerInfo
import com.intellij.codeInsight.navigation.NavigationGutterIconRenderer
import com.intellij.idea.TestFor
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.protobuf.lang.psi.PbEnumDefinition
import com.intellij.protobuf.lang.psi.PbMessageDefinition
import com.intellij.protobuf.lang.psi.PbPackageStatement
import com.intellij.protobuf.python.gutter.PbPythonLineMarkerProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.util.childrenOfType
import com.intellij.psi.util.descendantsOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.python.fixtures.pyTestModuleFixture
import com.jetbrains.python.fixtures.pyTestProjectFixture
import com.jetbrains.python.psi.PyClass
import com.jetbrains.python.psi.PyFile
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/protobuf/protoeditor-python/testData")
@TestFor(issues = ["IJPL-64759"], classes = [PbPythonLineMarkerProvider::class])
class PbPythonLineMarkerTest {
  private val pb by pbPythonFixture(moduleFixture)

  // A stub marker needs the .pyi file
  @Test
  fun testNoMessageLineMarkerWithoutStub(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    if (pb.fixture.tempDirFixture.getFile(context.generatedPyiFileName) != null) return@runWithGeneratedPb
    pb.fixture.configureByFile(context.protoFilePath)

    val markers = collectLineMarkers()
    assertThat(runReadActionBlocking { markers.filter { it.lineMarkerTooltip == PYTHON_STUB_MARKER_TOOLTIP } }).isEmpty()
  }

  // A file with the generated name, but generated from another .proto file, is not a target
  @Test
  fun testPackageStatementIgnoresFileGeneratedFromOtherProto(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.fixture.copyFileToProject("gen/import_from_pb2.py", "other/${context.generatedPyFileName}")
    try {
      pb.fixture.configureByFile(context.protoFilePath)

      val markers = collectLineMarkers()
      val packageMarkers = runReadActionBlocking { markers.filter { it.lineMarkerTooltip == GENERATED_PYTHON_MARKER_TOOLTIP } }
      checkMarker(packageMarkers.singleOrNull(), GENERATED_PYTHON_MARKER_TOOLTIP) { target ->
        assertEquals(pb.fixture.findFileInTempDir(context.generatedPyFileName), (target as PyFile).virtualFile)
      }
    }
    finally {
      pb.deleteFileFromProject("other/${context.generatedPyFileName}")
    }
  }

  companion object {
    private val projectFixture = pyTestProjectFixture()
    private val moduleFixture = projectFixture.pyTestModuleFixture()
    private val GENERATED_PYTHON_MARKER_TOOLTIP = PbPythonBundle.message("line.marker.generated.python")
    private val PYTHON_STUB_MARKER_TOOLTIP = PbPythonBundle.message("line.marker.python.stub")
  }

  // Package statement -> generated .py
  @Test
  fun testPackageStatementLineMarker(): Unit = pb.runWithGeneratedPb("all.proto") { context ->
    pb.fixture.configureByFile(context.protoFilePath)

    val packageStmt = runReadActionBlocking { pb.fixture.file.childrenOfType<PbPackageStatement>().firstOrNull() }
                      ?: error("Package statement not found in all.proto")

    val markers = collectLineMarkers()
    val packageMarker = runReadActionBlocking { markers.find { it.element?.parent == packageStmt } }
    checkMarker(packageMarker, GENERATED_PYTHON_MARKER_TOOLTIP) { target ->
      val targetFile = target as? PyFile ?: throw AssertionError("Target should be a Python file")
      assertEquals(context.generatedPyFileName, targetFile.name)
    }
  }

  // SomeMessage -> .pyi stub
  @Test
  fun testMessageLineMarker(): Unit = pb.runWithGeneratedPb("all.proto", requirePyi = true) { context ->
    pb.fixture.configureByFile(context.protoFilePath)

    val message = runReadActionBlocking { pb.fixture.file.descendantsOfType<PbMessageDefinition>().find { it.name == "SomeMessage" } }
                  ?: error("SomeMessage not found in all.proto")

    val markers = collectLineMarkers()
    val messageMarker = runReadActionBlocking { markers.find { it.element == message.nameIdentifier } }
    checkMarker(messageMarker, PYTHON_STUB_MARKER_TOOLTIP) { target ->
      checkClassTarget(target, "SomeMessage", context.generatedPyiFileName)
    }
  }

  // Nested_Message -> nested class in .pyi stub
  @Test
  fun testNestedMessageLineMarker(): Unit = pb.runWithGeneratedPb("all.proto", requirePyi = true) { context ->
    pb.fixture.configureByFile(context.protoFilePath)

    val nestedMessage = runReadActionBlocking { pb.fixture.file.descendantsOfType<PbMessageDefinition>().find { it.name == "Nested_Message" } }
                        ?: error("Nested_Message not found in all.proto")

    val markers = collectLineMarkers()
    val nestedMessageMarker = runReadActionBlocking { markers.find { it.element == nestedMessage.nameIdentifier } }
    checkMarker(nestedMessageMarker, PYTHON_STUB_MARKER_TOOLTIP) { target ->
      checkClassTarget(target, "Nested_Message", context.generatedPyiFileName)
    }
  }

  // SomeEnum -> .pyi stub
  @Test
  fun testEnumLineMarker(): Unit = pb.runWithGeneratedPb("all.proto", requirePyi = true) { context ->
    pb.fixture.configureByFile(context.protoFilePath)

    val enumDef = runReadActionBlocking { pb.fixture.file.descendantsOfType<PbEnumDefinition>().find { it.name == "SomeEnum" } }
                  ?: error("SomeEnum not found in all.proto")

    val markers = collectLineMarkers()
    val enumMarker = runReadActionBlocking { markers.find { it.element == enumDef.nameIdentifier } }
    checkMarker(enumMarker, PYTHON_STUB_MARKER_TOOLTIP) { target ->
      checkClassTarget(target, "SomeEnum", context.generatedPyiFileName)
    }
  }

  private fun collectLineMarkers(): List<LineMarkerInfo<*>> =
    pb.fixture.findAllGutters().mapNotNull {
      (it as? LineMarkerInfo.LineMarkerGutterIconRenderer<*>)?.lineMarkerInfo
    }

  private fun checkMarker(
    marker: LineMarkerInfo<*>?,
    expectedTooltip: String,
    checkTarget: (PsiElement) -> Unit,
  ) {
    marker ?: throw AssertionError("Line marker not found")

    assertEquals(expectedTooltip, runReadActionBlocking { marker.lineMarkerTooltip })

    val handler = marker.navigationHandler
    val targets = runReadActionBlocking { (handler as? NavigationGutterIconRenderer)?.targetElements }
                  ?: throw AssertionError("Unexpected navigation handler: $handler")

    assertEquals(1, targets.size)
    checkTarget(targets.first())
  }

  private fun checkClassTarget(target: PsiElement, expectedClassName: String, expectedFileName: String) {
    val targetClass = runReadActionBlocking { target.parent } as? PyClass ?: throw AssertionError("Target should be a Python class")
    assertEquals(expectedClassName, runReadActionBlocking { targetClass.name })
    assertEquals(expectedFileName, runReadActionBlocking { targetClass.containingFile.name })
  }
}
