package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.roots.ModuleRootManager
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.MavenDependencyUtil
import com.intellij.testFramework.junit5.TestApplication
import de.plushnikov.intellij.plugin.LombokTestUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.staticAnalysis.inspections.config.FixesStrategy
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestDataPath("\$CONTENT_ROOT/testData/QodanaLombokApplyTest")
@TestApplication
class QodanaLombokApplyTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val quickFixes by qodanaQuickFixesFixture(projectFixture, FixesStrategy.APPLY)
  private val qodana get() = quickFixes.qodana

  @BeforeEach
  fun setUp() {
    runBlocking(Dispatchers.EDT) {
      edtWriteAction {
        ModuleRootManager.getInstance(qodana.module).modifiableModel.apply {
          MavenDependencyUtil.addFromMaven(this, LombokTestUtil.LOMBOK_MAVEN_COORDINATES, false)
          commit()
        }
      }
    }
    IndexingTestUtil.waitUntilIndexesAreReady(qodana.project)
  }

  @Test
  fun testFieldsWithGetter() {
    quickFixes.runTest("qodana.single:LombokGetterMayBeUsed")
  }
}