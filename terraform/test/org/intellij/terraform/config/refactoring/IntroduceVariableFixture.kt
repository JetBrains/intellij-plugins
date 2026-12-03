// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.refactoring

import com.intellij.openapi.application.EDT
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.annotations.TestOnly
import java.util.function.Supplier

/**
 * Creates an [IntroduceVariableFixture] on the module of [projectFixture].
 * [projectFixture] must come from `sharedCodeInsightProjectFixture()`. Declare it as a static field, and declare the result as an
 * instance field.
 * [testDataPath] is the directory of the `<TestName>.tf` and `<TestName>.after.tf` files.
 * [createHandler] creates the refactoring handler, and [createOperation] creates its operation.
 */
@TestOnly
fun <T : PsiElement> introduceVariableFixture(
  projectFixture: TestFixture<Project>,
  testDataPath: String,
  createHandler: Supplier<BaseIntroduceVariableHandler<T>>,
  createOperation: IntroduceOperationFactory<T>,
): TestFixture<IntroduceVariableFixture<T>> = testFixture("introduceVariableFixture") { context ->
  val fixture = sharedCodeInsightFixture(projectFixture).init()
  fixture.testDataPath = testDataPath
  val testName = PlatformTestUtil.getTestName(context.extensionContext.requiredTestMethod.name, false)
  initialized(IntroduceVariableFixture(fixture, testName, createHandler, createOperation)) {}
}

/**
 * Creates the introduce operation for the [name] of the new variable. A `null` [name] lets the handler choose the name.
 */
fun interface IntroduceOperationFactory<T : PsiElement> {
  fun create(project: Project, editor: Editor, file: PsiFile, name: String?): BaseIntroduceOperation<T>
}

@TestOnly
class IntroduceVariableFixture<T : PsiElement>(
  val fixture: CodeInsightTestFixture,
  private val testName: String,
  private val createHandler: Supplier<BaseIntroduceVariableHandler<T>>,
  private val createOperation: IntroduceOperationFactory<T>,
) {
  /**
   * Configures `<TestName>.tf`, introduces the variable [name] at the caret, and compares the result with `<TestName>.after.tf`.
   * The in-place rename is off during the refactoring.
   */
  @JvmOverloads
  fun doTest(replaceAll: Boolean = true, name: String? = "foo") {
    fixture.configureByFile("$testName.tf")
    timeoutRunBlocking {
      withContext(Dispatchers.EDT) {
        val settings = fixture.editor.settings
        val inplaceEnabled = settings.isVariableInplaceRenameEnabled
        try {
          settings.isVariableInplaceRenameEnabled = false
          val handler = createHandler.get()
          val operation = createOperation.create(fixture.project, fixture.editor, fixture.file, name)
          operation.isReplaceAll = replaceAll
          handler.performAction(operation)
          fixture.checkResultByFile("$testName.after.tf")
        }
        finally {
          settings.isVariableInplaceRenameEnabled = inplaceEnabled
        }
      }
    }
  }
}
