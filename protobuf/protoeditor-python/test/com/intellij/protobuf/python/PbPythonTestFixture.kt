// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
@file:JvmName("PbPythonTestFixtures")

package com.intellij.protobuf.python

import com.intellij.openapi.application.PathManager
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.module.Module
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.protobuf.gencodeutils.ExpectationMarkerBase
import com.intellij.protobuf.ide.settings.BUNDLED_DESCRIPTOR
import com.intellij.protobuf.ide.settings.PbProjectSettings
import com.intellij.protobuf.python.PbPythonSourceContext.ApiVersion
import com.intellij.protobuf.python.PbPythonTestMocks.setupProtobufMocks
import com.intellij.psi.PsiFile
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.runInEdtAndWait
import com.jetbrains.python.fixtures.PyTestFixture
import com.jetbrains.python.fixtures.pyTestFixture
import com.jetbrains.python.fixtures.pyTestModuleFixture
import org.jetbrains.annotations.TestOnly

/** The test data directory of the Protobuf Python tests. */
internal val PB_PYTHON_TEST_DATA_PATH: String
  get() = PathManager.getHomeDir().toString() + "/contrib/protobuf/protoeditor-python/testData/"

/** The names of the generated files of one `.proto` file for one API version. */
internal data class GeneratedProtoContext(val apiVersion: ApiVersion, val baseName: String) {
  val importName: String = baseName + apiVersion.suffix
  val protoFilePath: String = "proto/$baseName.proto"
  val generatedPyFileName: String = "$importName.py"
  val generatedPyiFileName: String = "$importName.pyi"
}

/**
 * Creates a [PbPythonTestFixture] on the module of [moduleFixture], which comes from [pyTestModuleFixture].
 *
 * Declare it as an instance property, so that each test gets its own fixture.
 */
@TestOnly
internal fun pbPythonFixture(moduleFixture: TestFixture<Module>): TestFixture<PbPythonTestFixture> =
  pyTestFixture("pbPythonFixture", moduleFixture, PB_PYTHON_TEST_DATA_PATH, ::PbPythonTestFixture)

/**
 * The Protobuf Python test helpers on a [PyTestFixture]. Create it with [pbPythonFixture].
 *
 * The setup selects the bundled descriptor in the Protobuf settings of the project, and it adds the mock `google.protobuf`
 * package to the project.
 */
@TestOnly
internal class PbPythonTestFixture(fixture: CodeInsightTestFixture, testMethodName: String) : PyTestFixture(fixture, testMethodName) {

  override fun setUp() {
    PbProjectSettings.getInstance(fixture.project).descriptorPath = BUNDLED_DESCRIPTOR
    setupProtobufMocks(fixture)
  }

  /**
   * Prepares generated Protobuf and runs [action] for available Protobuf API versions.
   *
   * State for [action]: Generated Python code and `.proto` file are copied to the project.
   * Only one API version is present at a time.
   *
   * @param protoFile Name of the `.proto` file in [testData][PB_PYTHON_TEST_DATA_PATH]`/proto/`
   * @param requirePyi Whether to run with the `.pyi` stub file only.
   * Otherwise, runs both with and without `.pyi` by default
   * @param action The test logic to execute. Receives [GeneratedProtoContext]
   */
  internal fun runWithGeneratedPb(
    protoFile: String,
    requirePyi: Boolean = false,
    action: (GeneratedProtoContext) -> Unit,
  ) {
    val baseName = protoFile.removeSuffix(".proto")
    val sourceOfGeneratedPyFile = "gen/${baseName}${ApiVersion.V2.suffix}.py"
    val sourceOfGeneratedPyiFile = "gen/${baseName}${ApiVersion.V2.suffix}.pyi"

    fixture.copyDirectoryToProject("proto", "proto")

    for (apiVersion in ApiVersion.entries) {
      val context = GeneratedProtoContext(apiVersion, baseName)

      val withStubVariants = if (requirePyi) listOf(true) else listOf(false, true)

      for (withStub in withStubVariants) {
        fixture.copyFileToProject(sourceOfGeneratedPyFile, context.generatedPyFileName)

        if (withStub) {
          fixture.copyFileToProject(sourceOfGeneratedPyiFile, context.generatedPyiFileName)
        }

        try {
          action(context)
        }
        catch (e: Throwable) {
          val mode = if (withStub) "with .pyi" else "without .pyi"
          throw AssertionError("Failed with generated '${apiVersion.suffix}' file ($mode)", e)
        }
        finally {
          deleteFileFromProject(context.generatedPyFileName)
          if (withStub) {
            deleteFileFromProject(context.generatedPyiFileName)
          }
        }
      }
    }
  }

  /**
   * Loads test file.
   *
   * State after: [testFile] is pre-configured in [fixture].
   *
   * @param testFile Name of the `.py.test` file in [testData][PB_PYTHON_TEST_DATA_PATH]`/users/`.
   * `$importName` will be substituted with the generated `.py` file
   * based on the API version from [context].
   * @param context [GeneratedProtoContext] from [runWithGeneratedPb]
   */
  internal fun configureUser(
    testFile: String,
    context: GeneratedProtoContext,
  ) {
    val pythonTextRaw = VfsUtil.loadText(fixture.copyFileToProject("users/$testFile"))

    val pythonText = pythonTextRaw
      .replace("${ApiVersion.V2.suffix}.py", "${context.apiVersion.suffix}.py")
      .replace($$"$importName", context.importName)

    configureTestFile(pythonText)
  }

  /**
   * Runs [action] for matching pairs of expectation and caret.
   *
   * State before: Test file with carets should be pre-configured in [fixture].
   *
   * State for [action]: Test file with a single caret
   * at the current testing position is pre-configured in [fixture].
   *
   * @param expectationParser Parser function that produces expectation markers.
   * See [ExpectationMarkerBase]
   * @param action The test logic to execute. Receives a single expectation marker
   * and a human-readable line number of the caret (e.g., for logging).
   * For debugging, a conditional breakpoint on line number can be set
   */
  // TODO: Ensure tests run all carets and not skip something silently (preferably without hardcoding the counter)
  fun <T : ExpectationMarkerBase> testExpectations(
    expectationParser: (PsiFile) -> List<T>,
    action: (T, Int) -> Unit,
  ): Unit = runInEdtAndWait {
    val file = checkNotNull(fixture.file) { "Test file is not configured in fixture. Use configureUser(...)" }
    val expectations = expectationParser(file)
    val errors = mutableListOf<Throwable>()

    val cleanText = fixture.file.text
    val caretOffsets = fixture.editor.caretModel.allCarets.map { it.offset }
    fixture.editor.caretModel.removeSecondaryCarets()

    var lastStamp = fixture.editor.document.modificationStamp

    for (expectation in expectations) {
      for (caretOffset in caretOffsets.filter { expectation.textRange.contains(it) }) {
        if (fixture.editor.document.modificationStamp != lastStamp) {
          configureTestFile(cleanText)
          lastStamp = fixture.editor.document.modificationStamp
        }

        val lineNumber = fixture.editor.document.getLineNumber(caretOffset) + 1
        fixture.editor.caretModel.moveToOffset(caretOffset)

        try {
          action(expectation, lineNumber)
        }
        catch (e: Throwable) {
          errors.add(e)
        }
      }
    }

    if (errors.isNotEmpty()) {
      val message = errors.joinToString("\n") { it.message ?: it.toString() }
      throw AssertionError(
        "Failed with ${errors.size} error(s). " +
        "You can set a breakpoint using the line number provided by the failure message below:\n" +
        message
      ).apply {
        errors.forEach { addSuppressed(it) }
      }
    }
  }

  /** Configures [text] as `test.py`. A new file of the disk fixture would get another name, so the old file goes first. */
  private fun configureTestFile(text: String) {
    deleteFileFromProject("test.py")
    fixture.configureFromExistingVirtualFile(fixture.addFileToProject("test.py", text).virtualFile)
  }

  fun deleteFileFromProject(path: String) {
    val file = fixture.tempDirFixture.getFile(path) ?: return
    WriteAction.runAndWait<Throwable> {
      file.delete(this)
    }
  }
}
