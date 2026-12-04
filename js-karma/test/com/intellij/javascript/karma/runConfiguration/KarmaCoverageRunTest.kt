// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.karma.runConfiguration

import com.intellij.coverage.CoverageExecutor
import com.intellij.execution.ExecutorRegistry
import com.intellij.idea.IJIgnore
import com.intellij.javascript.karma.runConfiguration.infrastructure.KarmaRunConfigurationTestsBase
import com.intellij.javascript.karma.scope.KarmaScopeKind
import com.intellij.javascript.testFramework.runConfigurations.TestDataDir
import com.intellij.javascript.testFramework.runConfigurations.awaitCoverageData
import com.intellij.testFramework.IndexingTestUtil.Companion.waitUntilIndexesAreReady
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.nio.file.Path

@IJIgnore(issue = "For local development usage. Will be enabled on CI after setting up headless Chrome on CI for these kind of tests")
@TestApplication
class KarmaCoverageRunTest : KarmaRunConfigurationTestsBase() {
  @TestDataDir("coverageRun")
  @Test
  fun `a run with coverage loads the coverage of a source file`() {
    waitUntilIndexesAreReady(project)
    runInEdtAndWait {
      val runner = createRunConfigurationRunner()
      val configuration = runner.createConfiguration(project) {
        it.setScopeKind(KarmaScopeKind.ALL)
          .setConfigPath(getAbsolutePathToProjectDirOrFile("/karma.conf.js"))
      }.configuration
      val coverageExecutor = ExecutorRegistry.getInstance().getExecutorById(CoverageExecutor.EXECUTOR_ID)
      assertNotNull(coverageExecutor, "the coverage executor")
      runner.executeConfiguration(configuration, coverageExecutor!!)
      val coverageData = awaitCoverageData(project)

      val sourceFile = Path.of(getAbsolutePathToProjectDirOrFile("/src/sum.js")).toRealPath()
      val classData = coverageData.classes.entries.find { Path.of(it.key).toRealPath() == sourceFile }?.value
      assertNotNull(classData, "the coverage of $sourceFile in ${coverageData.classes.keys}")
      assertEquals(1, classData!!.getLineData(2)?.hits, "the hits of the function body")
    }
  }
}
