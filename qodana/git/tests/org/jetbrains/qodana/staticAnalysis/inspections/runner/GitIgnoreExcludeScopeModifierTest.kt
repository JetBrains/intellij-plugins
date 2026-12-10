package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.project.guessModuleDir
import com.intellij.openapi.project.modules
import com.intellij.psi.search.scope.packageSet.FilePatternPackageSet
import com.intellij.testFramework.junit5.TestApplication
import git4idea.repo.GitRepositoryManager
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.absolutePathString

@TestApplication
class GitIgnoreExcludeScopeModifierTest {
  private val projectFixture = qodanaRunnerProjectFixture()

  // All tests in this class share the same test data.
  private val vcs by qodanaRunnerWithVcsFixture(projectFixture, testDataBasePath = { testClass, _ -> Path.of(testClass.simpleName) })
  private val qodana get() = vcs.qodana

  @Test
  fun runQodanaWithoutGitIgnore() {
    qodana.runAnalysis()

    qodana.assertSarifSummary(
      "test-module/dir.java:7:5: Result of 'Dir.unusedResult()' is ignored",
      "test-module/dir/A.java:7:5: Result of 'A.unusedMethod()' is ignored",
      "test-module/dir/A.java:8:5: Result of 'A.unusedMethod()' is ignored",
      "test-module/dir/N.java:7:5: Result of 'N.unusedMethod()' is ignored",
      "test-module/dir/N.java:8:5: Result of 'N.unusedMethod()' is ignored",
    )
  }

  @Test
  fun runQodanaWithGitIgnore(): Unit = runBlocking {
    vcs.createGitIgnoreFile("/test-module/dir\n")

    val dir = qodana.project.modules.first().guessModuleDir()!!.toNioPath().resolve("dir")
    assertTrue(vcs.fileIsIgnored(dir))

    ensureIgnoredFilesLoaded()

    qodana.runAnalysis()

    qodana.assertSarifSummary(
      /* .gitignore '/test-module/dir' matches '/test-module/dir/..' but not '/test-module/dir.java' */
      "test-module/dir.java:7:5: Result of 'Dir.unusedResult()' is ignored"
    )
  }

  @Test
  fun runQodanaWithGitIgnorePart(): Unit = runBlocking {
    vcs.createGitIgnoreFile("/test-module/dir/A.java\n")

    val srcDir = qodana.project.modules.single().guessModuleDir()!!.toNioPath().resolve("dir")
    assertTrue(vcs.fileIsIgnored(srcDir.resolve("A.java")))
    assertFalse(vcs.fileIsIgnored(srcDir.resolve("N.java")))

    ensureIgnoredFilesLoaded()

    qodana.runAnalysis()

    qodana.assertSarifSummary(
      /* No problems in A.java, since it is listed in .gitignore. */
      "test-module/dir.java:7:5: Result of 'Dir.unusedResult()' is ignored",
      "test-module/dir/N.java:7:5: Result of 'N.unusedMethod()' is ignored",
      "test-module/dir/N.java:8:5: Result of 'N.unusedMethod()' is ignored",
    )
  }

  /**
   * The pattern syntax in `.gitignore` differs from the pattern syntax typically used in [FilePatternPackageSet];
   * see [the documentation](https://www.jetbrains.com/help/idea/scope-language-syntax-reference.html) and PackageSetTest.
   *
   * Ensure that at least the commonly used patterns are interpreted in the same way as in `.gitignore`.
   * It also shouldn't be possible to cause an exception by having a strange pattern in `.gitignore` that cannot be translated to the
   * PackageSet pattern syntax.
   */
  @Test
  fun `wildcards in gitignore`(): Unit = runBlocking {
    vcs.createGitIgnoreFile("/test-module/dir/[A-M].java\n")

    val srcDir = qodana.project.modules.single().guessModuleDir()!!.toNioPath().resolve("dir")

    assertTrue(vcs.fileIsIgnored(srcDir.resolve("A.java")))
    assertFalse(vcs.fileIsIgnored(srcDir.resolve("N.java")))

    ensureIgnoredFilesLoaded()

    qodana.runAnalysis()

    qodana.assertSarifSummary(
      /* .gitignore '/[A-M].java' matches 'A.java' but not 'N.java' */
      "test-module/dir.java:7:5: Result of 'Dir.unusedResult()' is ignored",
      "test-module/dir/N.java:7:5: Result of 'N.unusedMethod()' is ignored",
      "test-module/dir/N.java:8:5: Result of 'N.unusedMethod()' is ignored",
    )
  }

  @Test
  fun runQodanaWithGitIgnoreYaml(): Unit = runBlocking {
    vcs.createGitIgnoreFile("/test-module/dir\n")

    runYamlTest()
    qodana.assertSarifSummary(
      /* .gitignore '/test-module/dir' matches '/test-module/dir/..' but not '/test-module/dir.java' */
      "test-module/dir.java:7:5: Result of 'Dir.unusedResult()' is ignored"
    )
  }

  @Test
  fun runQodanaWithGitIgnorePartYaml(): Unit = runBlocking {
    vcs.createGitIgnoreFile("/test-module/dir/A.java\n")

    runYamlTest()

    qodana.assertSarifSummary(
      /* No problems in A.java, since it is listed in .gitignore. */
      "test-module/dir.java:7:5: Result of 'Dir.unusedResult()' is ignored",
      "test-module/dir/N.java:7:5: Result of 'N.unusedMethod()' is ignored",
      "test-module/dir/N.java:8:5: Result of 'N.unusedMethod()' is ignored",
    )
  }

  @Test
  fun `wildcards in gitignore yaml`(): Unit = runBlocking {
    vcs.createGitIgnoreFile("/test-module/dir/[A-M].java\n")

    runYamlTest()
    qodana.assertSarifSummary(
      /* .gitignore '/[A-M].java' matches 'A.java' but not 'N.java' */
      "test-module/dir.java:7:5: Result of 'Dir.unusedResult()' is ignored",
      "test-module/dir/N.java:7:5: Result of 'N.unusedMethod()' is ignored",
      "test-module/dir/N.java:8:5: Result of 'N.unusedMethod()' is ignored",
    )
  }

  private suspend fun runYamlTest() {
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.fromPath(qodana.getTestDataPath("inspection-profile.yaml").absolutePathString()),
      )
    }

    ensureIgnoredFilesLoaded()

    qodana.runAnalysis()
  }

  private suspend fun ensureIgnoredFilesLoaded() {
    val untrackedFilesHolder = GitRepositoryManager.getInstance(qodana.project).repositories.single().untrackedFilesHolder
    untrackedFilesHolder.invalidate()
    untrackedFilesHolder.awaitNotBusy()
  }
}
