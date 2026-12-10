package org.jetbrains.qodana.js

import com.intellij.openapi.application.PluginPathManager
import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.indexing.FileBasedIndex
import com.jetbrains.clones.index.HashFragmentIndex
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Test
import java.nio.file.Path

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaRunnerTest")
@TestApplication
class QodanaRunnerTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Path.of(PluginPathManager.getPluginHomePath("qodana"), "js", "test-data"))

  @Test
  fun testDuplicatedCodeInspection(): Unit = runBlocking {
    buildHashFragmentIndex()
    useDuplicatedCodeProfile()
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  /**
   * `Excluded.js` is out of the scope of the inspection, so its fragment has no row in the tool
   * result database. That one fragment must not remove the whole cluster.
   */
  @Test
  fun testDuplicatedCodeExcludedFragment(): Unit = runBlocking {
    buildHashFragmentIndex()
    useDuplicatedCodeProfile(exclude = listOf(InspectScope("DuplicatedCode", listOf("test-module/Excluded.js"))))
    qodana.runAnalysis()

    qodana.assertSarifResultLocations("test-module/App.js:3", "test-module/App.js:14")
  }

  /**
   * `Big.js` and `Other.js` hold the blocks P and Q, and `Small.js` holds only the block P.
   * The inspection drops the clone of P in the two larger files, because P is nested in the clone of
   * P and Q there. The aggregate report still names both fragments, so the report must keep them.
   */
  @Test
  fun testDuplicatedCodeNestedFragment(): Unit = runBlocking {
    buildHashFragmentIndex()
    useDuplicatedCodeProfile()
    qodana.runAnalysis()

    qodana.assertSarifResultLocations(
      "test-module/Big.js:2",
      "test-module/Big.js:3",
      "test-module/Other.js:2",
      "test-module/Other.js:3",
      "test-module/Small.js:3",
    )
  }

  @Test
  fun `testEmbedded problem`(): Unit = runBlocking {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:CssInvalidHtmlTagReference"),
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  private fun useDuplicatedCodeProfile(exclude: List<InspectScope> = emptyList()) {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:DuplicatedCode"),
        exclude = exclude,
        disableSanityInspections = true,
        runPromoInspections = false
      )
    }
  }

  private fun buildHashFragmentIndex() {
    HashFragmentIndex.requestRebuild()
    invokeAndWaitIfNeeded {
      PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
      IndexingTestUtil.waitUntilIndexesAreReady(qodana.project)
      FileBasedIndex.getInstance().ensureUpToDate(HashFragmentIndex.NAME, qodana.project, GlobalSearchScope.projectScope(qodana.project))
    }
  }
}
