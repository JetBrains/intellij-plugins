// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.actions

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.openapi.application.runReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.assertEqualsToFile
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.common.waitUntilAssertSucceeds
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.withTimeout
import org.intellij.terraform.TfTestUtils
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@TestApplication
internal class TfAddRequiredProvidersBlockTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private lateinit var testMethodName: String

  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testMethodName = testInfo.testMethod.get().name
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String = "${TfTestUtils.getTestDataPath()}/terraform/addRequiredProviders"


  private fun doCompletionWithDelay() {
    val filePath = "${PlatformTestUtil.getTestName(testMethodName, true)}/main"
    myFixture.configureByFile("$filePath.tf")
    val variants = myFixture.complete(CompletionType.BASIC, 2)
    assertNull(variants)
    timeoutRunBlocking {
      waitForImportProviderTasks(myFixture.project)
      waitUntilAssertSucceeds("Cannot complete variants asynchronously for test file: $filePath") {
        myFixture.checkResultByFile("$filePath.after.tf")
      }
    }
  }

  @Test
  fun testAddProviderToEmptyFile() {
    doCompletionWithDelay()
  }

  @Test
  fun testAddResourceToEmptyFile() {
    doCompletionWithDelay()
  }

  @Test
  fun testAddProviderToEmptyTerraformBlock() {
    doCompletionWithDelay()
  }

  @Test
  fun testAddProviderToExistingProvidersList() {
    doCompletionWithDelay()
  }

  @Test
  fun testAddProviderForEphemeralBlock() {
    doCompletionWithDelay()
  }

  @Test
  fun testAddProviderToAnotherFile() {
    val filePaths = listOf("main", "providers").map { "${getTestDataPath()}/${PlatformTestUtil.getTestName(testMethodName, true)}/$it" }

    val psiFiles = myFixture.configureByFiles(*filePaths.map { "$it.tf" }.toTypedArray())
    val variants = myFixture.complete(CompletionType.BASIC, 2)
    assertNull(variants)

    timeoutRunBlocking { waitForImportProviderTasks(myFixture.project) }
    runInEdtAndWait {
      PsiDocumentManager.getInstance(myFixture.project).commitAllDocuments()
    }

    runReadAction {
      psiFiles.forEachIndexed { index, psiFile ->
        val expectedFile = File("${filePaths[index]}.after.tf")
        assertEqualsToFile(
          "File ${psiFile.name} does not match expected content",
          expectedFile,
          psiFile.text.trim()
        )
      }
    }
  }
}

internal suspend fun waitForImportProviderTasks(project: Project) {
  ImportProviderService.getInstance(project).coroutineScope.suspendUntilAllJobsCompleted()
}

/**
 * Inspired by com/intellij/amper/testUtils.kt:43
 */
internal suspend fun CoroutineScope.suspendUntilAllJobsCompleted(timeout: Duration = 3.seconds) {
  val job = coroutineContext.job
  withTimeout(timeout) {
    job.children.forEach { it.join() }
  }
}