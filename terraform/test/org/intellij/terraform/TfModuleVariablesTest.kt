// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform

import com.intellij.codeInsight.codeVision.CodeVisionHost
import com.intellij.codeInsight.codeVision.ui.model.CodeVisionListData
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runWriteActionAndWait
import com.intellij.openapi.application.writeIntentReadAction
import com.intellij.openapi.components.service
import com.intellij.openapi.progress.blockingContextToIndicator
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.TestModeFlags
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.fixtures.impl.CodeInsightTestFixtureImpl
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.utils.codeVision.CodeVisionTestUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.intellij.terraform.config.inspection.HclBlockMissingPropertyInspection
import org.intellij.terraform.config.inspection.TfDuplicatedVariableInspection
import org.intellij.terraform.config.inspection.TfVARSIncorrectElementInspection
import org.intellij.terraform.config.model.TypeModelProvider
import org.intellij.terraform.config.model.local.TfLocalSchemaService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class TfModuleVariablesTest : TfModuleVariablesTestBase("terraform/variables/tf-modules-subdirs") {

  @Test
  fun testModuleVariableDeclarationRename(): Unit = timeoutRunBlocking {
    val file = myFixture.configureByFile("modules/fake_module/variables.tf")
    val varToRename = file.text.indexOf("fake_var_1")
    edtWriteAction {
      myFixture.editor.caretModel.moveToOffset(varToRename + 1)
    }
    val findUsages = readAction {
      blockingContextToIndicator {
        val elementAtCaret = myFixture.elementAtCaret
        myFixture.findUsages(elementAtCaret)
      }
    }

    assertEquals(1, findUsages.size)
    assertThat(myFixture.getCodeVisionsForCaret()).contains("1 usage")
    edtWriteAction { myFixture.renameElementAtCaret("new_fake_var_1") }
    myFixture.checkResult("main.tf", """
      module "main" {
        source = "./modules/fake_module"

        new_fake_var_1 = ""
        fake_var_2 = ""

        fake_var_4 = ""
      }
      
      module "this" {
        source    = "cloudposse/label/null"
        version   = "0.25.0"
        namespace = "em"
        stage     = "test-stage"
        name      = "test-name"
        delimiter = "-"
      }
      
    """.trimIndent(), true)
  }

}

internal suspend fun CodeInsightTestFixture.getCodeVisionsForCaret(): List<String> {
  TestModeFlags.set(CodeVisionHost.isCodeVisionTestKey, true, testRootDisposable)
  val visionHost = project.service<CodeVisionHost>()
  doHighlighting()
  withContext(Dispatchers.EDT) {
    CodeVisionTestUtil.waitForCodeVisionSync(editor, visionHost, testRootDisposable)
  }

  return readAction {
    val doc = this.editor.document
    val lineNumber = doc.getLineNumber(this.editor.caretModel.offset)
    val inlays = this.editor.inlayModel.getAfterLineEndElementsForLogicalLine(lineNumber)
    inlays.flatMap {
      it.getUserData(CodeVisionListData.KEY)?.visibleLens?.map { it.longPresentation } ?: emptyList()
    }
  }
}


@TestApplication
class TfModuleVariablesUninitialisedTest : TfModuleVariablesTestBase("terraform/variables/tf-modules-subdirs-uninitialised")

@TestApplication
abstract class TfModuleVariablesTestBase(private val testDataRoot: String) {
  companion object {
    @JvmStatic
    protected val projectFixture: TestFixture<Project> = sharedCodeInsightProjectFixture()
  }

  protected val myFixture: CodeInsightTestFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUpModuleVariables() {
    myFixture.testDataPath = TfTestUtils.getTestDataPath()
    (myFixture as CodeInsightTestFixtureImpl).canChangeDocumentDuringHighlighting(true)
    TypeModelProvider.globalModel // ensure loaded, to avoid falling on the timeout
    myFixture.enableInspections(
      TfVARSIncorrectElementInspection::class.java,
      TfDuplicatedVariableInspection::class.java,
      HclBlockMissingPropertyInspection::class.java,
    )
    runWriteActionAndWait {
      myFixture.copyDirectoryToProject(testDataRoot, ".")
    }
    timeoutRunBlocking {
      myFixture.project.service<TfLocalSchemaService>().awaitModelsReady()
    }
  }

  @Test
  fun testMissingVariables() {
    myFixture.testHighlighting("main.tf")
  }

  @Test
  fun testMainVariables() {
    myFixture.testHighlighting("variables.tf")
  }

  @Test
  fun testDuplicateInModule() {
    myFixture.testHighlighting("modules/fake_module/variables.tf")
  }

}